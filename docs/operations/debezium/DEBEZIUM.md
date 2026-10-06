# Debezium CDC operasyon notları

Servisler PostgreSQL transactional outbox kullanır. Flyway outbox tablolarını hazırlar; Debezium `pgoutput` WAL akışını Kafka'ya taşır. `debezium-connector-init` Compose servisi, Kafka Connect sağlıklı olduktan sonra `docker-compose.yaml` içindeki Compose config'lerinden script ve connector tanımlarını alarak kayıt yapar. Coolify'ın Compose dizinlerine bind mount etmemesi nedeniyle connector init host path mount'larına bağlı değildir.

## Connector kaynakları

| Connector | PostgreSQL host / database | Slot | Publication | Topic prefix |
|-----------|-----------------------------|------|-------------|--------------|
| `user-outbox-connector` | `postgres-user` / `user_db` | `debezium_user` | `dbz_user_outbox_pub` | `user_server` |
| `debate-outbox-connector` | `postgres-debate` / `debate_db` | `debezium_debate` | `dbz_debate_outbox_pub` | `debate_server` |
| `file-outbox-connector` | `postgres-shared` / `file_db` | `debezium_file` | `dbz_file_outbox_pub` | `file_server` |
| `notification-outbox-connector` | `postgres-shared` / `notification_db` | `debezium_notification` | `dbz_notification_outbox_pub` | `notification_server` |

Her connector `public.outbox_events` tablosunu okur, `aggregatetype` alanıyla topic'i seçer ve `aggregateid` değerini Kafka key'i yapar. Notification event'leri `notification.events` topic'ine gider. Connector konfigürasyonları `register-*-outbox-connector.json` dosyalarında tutulur.

## PostgreSQL rolleri ve publication'lar

İlk kurulumda, boş PostgreSQL volume'larında init script'leri uygulama rollerini ve `debezium` replication rolünü oluşturur. Shared PostgreSQL init script'i `file_db` ve `notification_db` veritabanlarını ayrı uygulama rolleriyle hazırlar. Bu roller, Flyway şemaları, outbox tabloları ve publication'lar ayrı kalır.

`wal_level=logical`, `max_wal_senders=4`, `max_replication_slots=4` ve `max_slot_wal_keep_size=2GB` Compose ayarlarıdır. Publication'lar outbox Flyway tablosu oluştuktan sonra hazırlanır:

```bash
bash scripts/prepare-outbox-publications.sh
```

Script user, debate, file ve notification veritabanlarında Debezium SELECT yetkilerini ve publication'ları idempotent biçimde oluşturur. PostgreSQL yönetici rolünü sunucuda `POSTGRES_USER` olarak dışarı aktarırsan onu kullanır; aksi halde ilgili container'ın `POSTGRES_USER` değerini okur. Connector'da `publication.autocreate.mode=disabled` olduğundan publication önceden bulunmalıdır.

## Sıfırdan ilk kurulum sırası

Bu akış yeni ve boş PostgreSQL/Kafka Connect volume'ları varsayar; mevcut production database/volume taşımak için kullanılmaz.

1. PostgreSQL ve Kafka Connect container'larını başlatıp health durumlarını doğrula. PostgreSQL data directory boş olmalıdır; init script'leri yalnız ilk `initdb` sırasında çalışır.
2. Config Server ve uygulama servislerini başlat. API gateway rotası deploy ile açılır. Flyway migration'ları outbox tablolarını oluşturur; bu sırada kullanıcı trafiği event üretebilir.
3. Uygulama migration'ları outbox tablolarını oluşturduktan sonra host'tan bir kere `bash scripts/prepare-outbox-publications.sh` çalıştır. Bu adım PostgreSQL rollerine SELECT izni verir ve publication'ları hazırlar.
4. Coolify deploy'unda Compose `debezium-connector-init` servisini Kafka Connect sağlıklı olduktan sonra çalıştırır ve connector tanımlarını kaydeder. Script ve dört connector tanımı `docker-compose.yaml` içinde taşınır; hostta ek dosya gerekmez. Kafka Connect REST host'a publish edilmez.
5. `connector-init` loglarını ve Kafka Connect status endpoint'inde dört connector/task'ın durumunu doğrula. Bundan sonra oluşan event'ler CDC ile aktarılır; connector'lar hazır olmadan oluşmuş event'ler kaçırılmış olabilir.

Connector'larda `snapshot.mode=never` kullanılır. İlk kurulumda connector'lar başlamadan outbox event'i üretilmemeli; önceki kayıtların snapshot'ı alınmaz.

Compose'da API gateway'in Traefik rotası ilk deploy'dan itibaren açıktır. Bu nedenle connector'lar `RUNNING` olmadan gelen kullanıcı istekleri outbox event'i üretebilir ve bu kayıtlar sonradan connector'a aktarılmaz. İlk kurulumda bu kısa CDC penceresi kabul edilir; migration'lar biter bitmez publication ve connector adımlarını geciktirmeden tamamla.

## Kontrol komutları

```bash
docker exec kafka-connect curl -fsS http://localhost:8083/connectors
docker exec kafka-connect curl -fsS http://localhost:8083/connectors/notification-outbox-connector/status
docker exec postgres-shared sh -lc 'psql -X -U "$POSTGRES_USER" -d postgres' <<'SQL'
SELECT
    slot_name,
    database,
    active,
    wal_status,
    pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)::bigint) AS retained_wal,
    safe_wal_size AS safe_wal_remaining_bytes,
    CASE
        WHEN wal_status = 'lost' THEN 'CRITICAL: LOST'
        WHEN wal_status = 'unreserved' THEN 'CRITICAL: UNRESERVED'
        WHEN safe_wal_size <= 268435456 THEN 'CRITICAL'
        WHEN safe_wal_size <= 536870912 THEN 'WARNING'
        ELSE 'OK'
    END AS status
FROM pg_replication_slots
WHERE slot_type = 'logical'
ORDER BY safe_wal_size NULLS FIRST;
SQL
```

Slot sorgusunu `user-pg`, `debate-pg` ve `postgres-shared` üzerinde ayrı ayrı çalıştır. `safe_wal_size` PostgreSQL'in slot WAL sınırına ulaşmadan önce kalan kapasitesidir. 512 MiB altı uyarı, 256 MiB altı kritik kabul edilir. `wal_status=unreserved` ise gerekli WAL dosyaları bir sonraki checkpoint'te temizlenebilir; `lost` ise slot artık kullanılamaz. Eşikler 2 GiB slot başı `max_slot_wal_keep_size` ayarına göre belirlenmiştir.

Slot pasif veya `safe_wal_size` düşükse önce Kafka Connect connector/task durumunu ve Connect loglarını kontrol et; Connect arızasını ve ağ/DB erişimini giderip slotu WAL sınırına gelmeden ilerlet. Slotu elle silme veya connector'ı yeniden yaratma. `wal_status=lost` olduğunda `snapshot.mode=never` geçmiş outbox kayıtlarını otomatik yüklemez. Connector'ı yeniden kaydetmek kayıp event'leri geri getirmez; tekrar kaydı öncesi outbox replay planı gerekir. Config Server'da outbox retention user, debate ve notification için 1 saat, file için 7 saattir; cleanup zamanlaması fiziksel silmeyi geciktirebilir ama bu süreler replay garantisi değildir. Olay gecikmeden ele alınmalıdır.

Bu sorgu runbook kontrolüdür, Grafana alert değildir. Mevcut Alloy config PostgreSQL slot metriklerini scrape etmez. Otomatik Cloud alarmı için Alloy'un gömülü PostgreSQL exporter'ı, yalnız izleme yetkili ayrı DB rolü ve slot durumunu dışa çıkaran özel query gerekir; bu kurulum tamamlanana kadar slotlar için otomatik alarm varmış gibi kabul edilmemelidir.

Kafka UI yapılandırması değiştirilmedi. Coolify'daki healthcheck, restart ve recovery politikaları Compose başlangıç sırasının yerine geçmez; Kafka Connect, PostgreSQL health, lag ve slot WAL kullanımı ayrıca izlenmelidir.
