# Debezium CDC operasyon notları

Servisler PostgreSQL transactional outbox kullanır. Flyway outbox tablolarını hazırlar; Debezium `pgoutput` WAL akışını Kafka'ya taşır. Production Coolify `debezium-connector-init` servisi, Kafka Connect sağlıklı olduktan sonra `docker-compose.infra.yaml` içindeki inline Compose config'lerinden script ve connector tanımlarını alarak kayıt yapar. Yerel tam yığın `docker-compose.yaml` dosyası da bu tanımların kopyasını içerir. Coolify'ın Compose dizinlerine bind mount etmemesi nedeniyle connector init host path mount'larına bağlı değildir.

## Connector kaynakları

| Connector | PostgreSQL host / database | Slot | Publication | Topic prefix |
|-----------|-----------------------------|------|-------------|--------------|
| `user-outbox-connector` | `postgres-user` / `user_db` | `debezium_user` | `dbz_user_outbox_pub` | `user_server` |
| `debate-outbox-connector` | `postgres-debate` / `debate_db` | `debezium_debate` | `dbz_debate_outbox_pub` | `debate_server` |
| `file-outbox-connector` | `postgres-shared` / `file_db` | `debezium_file` | `dbz_file_outbox_pub` | `file_server` |
| `notification-outbox-connector` | `postgres-shared` / `notification_db` | `debezium_notification` | `dbz_notification_outbox_pub` | `notification_server` |

Her connector `public.outbox_events` tablosunu okur, `aggregatetype` alanıyla topic'i seçer ve `aggregateid` değerini Kafka key'i yapar. Notification event'leri `notification.events` topic'ine gider. Connector konfigürasyonları Compose `configs` içinde inline tutulur.

## PostgreSQL rolleri ve publication'lar

İlk kurulumda, boş PostgreSQL volume'larında init script'leri uygulama rollerini ve `debezium` replication rolünü oluşturur. Shared PostgreSQL init script'i `file_db` ve `notification_db` veritabanlarını ayrı uygulama rolleriyle hazırlar. Bu roller, Flyway şemaları, outbox tabloları ve publication'lar ayrı kalır.

`wal_level=logical`, `max_wal_senders=4`, `max_replication_slots=4` ve `max_slot_wal_keep_size=2GB` Compose ayarlarıdır. Publication'lar outbox Flyway tablosu oluştuktan sonra hazırlanır:

```bash
bash scripts/prepare-outbox-publications.sh
```

Script user, debate, file ve notification veritabanlarında Debezium SELECT yetkilerini ve publication'ları idempotent biçimde oluşturur. PostgreSQL yönetici rolünü sunucuda `POSTGRES_USER` olarak dışarı aktarırsan onu kullanır; aksi halde ilgili container'ın `POSTGRES_USER` değerini okur. Connector'da `publication.autocreate.mode=disabled` olduğundan publication önceden bulunmalıdır.

## Sıfırdan ilk kurulum sırası

Bu akış yeni ve boş PostgreSQL/Kafka Connect volume'ları varsayar; mevcut production database/volume taşımak için kullanılmaz.

1. Yeni ve boş volume'larla production infrastructure Compose kaynağını deploy et. PostgreSQL, Kafka ve Kafka Connect health durumlarını doğrula. PostgreSQL init script'leri yalnız ilk `initdb` sırasında çalışır.
2. Config Server, Eureka ve uygulamaları başlat fakat `api-gateway`'i deploy etme. Flyway migration'ları dört `outbox_events` tablosunu oluşturur; bu sırada public trafik kapalı kalır.
3. Migration'lar tamamlandıktan sonra Coolify host Docker daemon'ına erişen oturumdan `bash scripts/prepare-outbox-publications.sh` çalıştır. Bu adım PostgreSQL rollerine SELECT izni verir ve publication'ları hazırlar.
4. `debezium-connector-init` ilk infra deploy'unda connector'ları kaydeder. Tablolar/publication'lar henüz yoksa connector task'ları `FAILED` olabilir. Publication hazırlığından sonra başarısız connector/task'ları Kafka Connect REST API veya Coolify terminali üzerinden restart et.
5. Kafka Connect status endpoint'inde dört connector ve task'ın `RUNNING` olduğunu doğrula. Sonra `api-gateway`'i deploy et ve public trafiği aç. Kafka Connect REST host'a publish edilmez.

Connector'larda `snapshot.mode=never` kullanılır. İlk kurulumda connector'lar başlamadan outbox event'i üretilmemeli; önceki kayıtların snapshot'ı alınmaz.

Production Coolify kurulumunda API gateway Debezium connector'ları `RUNNING` olana kadar deploy edilmez; böylece ilk public istekler connector'lar hazır olmadan event üretmez. Yerel tam yığın Compose'ta gateway aynı compose yığınıyla birlikte açılabilir; bu yerel kullanım production ilk kurulum sırasının yerine geçmez.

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

Kafka UI production altyapı Compose kaynağında çalışır. Coolify'daki healthcheck, restart ve recovery politikaları Compose başlangıç sırasının yerine geçmez; Kafka Connect, PostgreSQL health, lag ve slot WAL kullanımı ayrıca izlenmelidir.
