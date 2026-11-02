# Debezium CDC production operasyonu

Servisler PostgreSQL transactional outbox kullanır. Flyway, her producer veritabanında public.outbox_events tablosunu oluşturur; Debezium PostgreSQL pgoutput WAL akışını Kafka'ya taşır. Publication autocreate kapalıdır, bu nedenle publication'lar tablolar migration ile oluştuktan sonra hazırlanmalıdır.

Production'da CDC kurulumu ayrı Coolify Compose kaynağı olan [docker-compose.cdc-bootstrap.yaml](../../../docker-compose.cdc-bootstrap.yaml) ile otomatik yürür. Connector script'leri ve JSON dosyaları [docker/Dockerfile.cdc-bootstrap](../../../docker/Dockerfile.cdc-bootstrap) tarafından image içine kopyalanır. Bu kaynak bind mount veya sunucuya SSH ile dosya kopyalama gerektirmez. Yerel full-stack Compose tanımı [docker-compose.yaml](../../../docker-compose.yaml) içindedir.

## Connector envanteri

| Connector | PostgreSQL alias / database | Slot | Publication | Topic prefix |
|---|---|---|---|---|
| user-outbox-connector | postgres-user / user_db | debezium_user | dbz_user_outbox_pub | user_server |
| debate-outbox-connector | postgres-debate / debate_db | debezium_debate | dbz_debate_outbox_pub | debate_server |
| file-outbox-connector | postgres-shared / file_db | debezium_file | dbz_file_outbox_pub | file_server |
| notification-outbox-connector | postgres-shared / notification_db | debezium_notification | dbz_notification_outbox_pub | notification_server |

Dört connector da public.outbox_events okur; pgoutput, snapshot.mode=never ve publication.autocreate.mode=disabled kullanır. EventRouter topic'i aggregatetype alanından üretir, Kafka key olarak aggregateid değerini kullanır. Notification event'leri notification.events topic'ine gider. Konfigürasyonlar debezium/ altındaki JSON dosyalarından gelir.

## PostgreSQL hazırlığı

Infra Compose her PostgreSQL instance'ında aşağıdaki mantıksal replikasyon ayarlarını kullanır:

- wal_level=logical
- max_wal_senders=4
- max_replication_slots=4
- max_slot_wal_keep_size=2GB

Boş data directory ilk kez başlatılırken docker/init-scripts/ ilgili uygulama rollerini ve debezium replication rolünü oluşturur. Shared instance file_db ve notification_db'yi ayrı owner rolleriyle oluşturur. Bu init dosyaları mevcut volume yeniden deploy edildiğinde çalışmaz; var olan DB rol/parola değişiklikleri ayrıca uygulanmalıdır.

Workflow, docker-compose.infra.yaml veya docker/init-scripts/ değişikliğinde önce infra kaynağını deploy eder, ardından user, debate, file ve notification producer servislerini deploy ederek Flyway migration'larını çalıştırır. CDC bootstrap bundan sonra publication-init adımını çalıştırır:

1. PostgreSQL alias'larının ortak Coolify ağı üzerinden çözüldüğünü doğrular.
2. Dört database'de public.outbox_events tablosu oluşana kadar varsayılan 15 dakika bekler.
3. Debezium'a CONNECT, schema USAGE ve outbox SELECT izinlerini verir.
4. Her database için publication'ı idempotent hazırlar.

connector-init publication-init başarıyla bittikten sonra Kafka Connect REST API'den konfigürasyonu okur. Connector yoksa kaydeder, değişmişse günceller, FAILED connector/task varsa bir kez restart ister ve connector ile tüm task'ların RUNNING olmasını bekler. Başarı işareti yalnız bu adımlar tamamlanınca yazılır. cdc-ready bu işareti ve tüm connector/task durumlarını her 30 saniyede bir kontrol eder.

Publication hazırlığı connector kaydetmez; connector init de Flyway migration'ı çalıştırmaz. Bu sıralama production deployment için zorunludur. Outbox tabloları bekleme süresi dolarsa servis migration loglarını, DB adlarını ve shared network alias'larını kontrol edin.

## Deployment ve Coolify ayarları

- Infra ve CDC Compose kaynakları aynı predefined production Docker ağına bağlanır. Bu ağda postgres-user, postgres-debate, postgres-shared ve kafka-connect alias'larının gerçekten çözüldüğünü doğrulayın.
- CDC resource environment'ında aynı PostgreSQL admin kullanıcı/parolası ile DB adı ve owner rolü shared değerlerinden bağlanır. DB adı/owner farkı publication izinlerini yanlış role verir.
- DEBEZIUM_DB_PASSWORD Kafka Connect worker'ına ve PostgreSQL init betiklerine verilir; CDC Bootstrap resource'a verilmesi gerekmez.
- Kafka Connect REST portu 8083 host'a publish edilmez. Kontrolü Coolify terminali veya aynı internal network'teki yetkili bir container'dan yapın.
- GitHub Actions CDC image değişikliklerini main ve commit SHA etiketiyle yayınlar, sonra CDC Compose webhook'unu çağırır. Workflow Coolify deployment API status'unu bekler; kendi içinde cdc-ready health veya connector durumunu ayrıca sorgulamaz. Bu yüzden deployment tamamlandı mesajı connector'ların sağlıklı olduğunun tek başına kanıtı değildir. Coolify'da cdc-ready healthy ve her connector/task RUNNING durumunu kontrol edin.
- İlk kurulumda public gateway trafiğini ancak migration, connector health ve uygulama smoke kontrolleri tamamlandıktan sonra açın.

İlk kurulumda workflow_dispatch'ta `Full stack: build + deploy` infra, Alloy, uygulamalar, CDC ve gateway'i sırayla deploy eder. `Platform: build CDC + deploy infra, CDC, Alloy` infra, Alloy ve CDC'yi deploy eder, ancak uygulama migration'larını çalıştırmaz; yalnız migration'lar tamamlanmış veritabanında kullanın. `Build + deploy Spring services` yalnız Spring servislerini deploy eder. Hiçbir mod volume temizlemez veya veritabanı boşluğunu kendisi tespit etmez. `COOLIFY_CDC_BOOTSTRAP_RESOURCE_UUID` gerekmez. Coolify Git auto-deploy kapalı olmalıdır.

Production'da scripts/prepare-outbox-publications.sh dosyasını sunucuda elle çalıştırmak veya connector'ları elle kaydetmek normal kurulum yöntemi değildir. Scriptler bootstrap image'ında çalışır. Arıza halinde önce Coolify deployment logları, publication-init, connector-init ve cdc-ready servis logları incelenir. Yeniden deneme için Actions akışını kullanın; connector veya replication slot'ı silmek event kaybına yol açabilir.

Dedicated CDC-only workflow_dispatch seçeneği yoktur. `Platform: build CDC + deploy infra, CDC, Alloy` CDC'yi tekrar çalıştırırken infra ve Alloy'u da deploy eder, uygulama servislerini yeniden deploy etmez. Mevcut veritabanında publication/connector bootstrap'ını tekrarlamadan önce bu kaynakların yeniden başlatılma etkisini değerlendirin.

## Sağlık kontrolü

Coolify terminali/internal network erişiminden Kafka Connect durumları sorgulanabilir:

    curl -fsS http://kafka-connect:8083/connectors
    curl -fsS http://kafka-connect:8083/connectors/user-outbox-connector/status
    curl -fsS http://kafka-connect:8083/connectors/debate-outbox-connector/status
    curl -fsS http://kafka-connect:8083/connectors/file-outbox-connector/status
    curl -fsS http://kafka-connect:8083/connectors/notification-outbox-connector/status

Her cevapta connector.state RUNNING, tasks en az bir adet ve her task state RUNNING olmalıdır. Durum JSON'unda FAILED veya RUNNING dışı bir task varsa Kafka Connect logları, DB bağlantısı, publication ve replication slot kontrol edilmelidir.

Publication doğrulaması için ilgili database üzerinde:

    SELECT pubname, schemaname, tablename
    FROM pg_publication_tables
    WHERE tablename = 'outbox_events'
    ORDER BY pubname;

Beklenen publication adları üstteki envanter tablosundadır. Sorguyu user_db, debate_db, file_db ve notification_db üzerinde ayrı ayrı çalıştırın.

## Replication slot WAL riski

Connect kesintisi sürerken logical replication slot, PostgreSQL WAL dosyalarının temizlenmesini engelleyebilir. Her üç PostgreSQL instance'ındaki slotları izleyin. PostgreSQL 17'de aşağıdaki sorgu slot durumunu ve sınıra kalan WAL kapasitesini gösterir:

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

safe_wal_size 512 MiB altında uyarı, 256 MiB altında kritik kabul edilir. wal_status=unreserved ise WAL temizlenebilir; lost ise slot kullanılamaz. Bu sorgu elle işletilecek runbook kontrolüdür; Alloy PostgreSQL slot metriklerini scrape etmez ve bu alan için otomatik Grafana alert yoktur.

Slot kaybı olduğunda connector'ı yeniden oluşturmak geçmiş event'leri geri getirmez. snapshot.mode=never olduğu için PostgreSQL snapshot alınmaz. Outbox cleanup user ve notification servislerinde 1 saat; debate-service'te 24 saat; file-service'te 7 saattir. Debate DB'de 24 saatlik retention, Debezium connector lag'i için alarm kurmayı zorunlu kılar: connector ve task lag'i 24 saati aşarsa yayımlanmamış outbox kayıtları cleanup scheduler'ı tarafından silinir ve bu event kaybı kalıcıdır. Connector lag ve replication slot `retained_wal` değerlerinin tek başına elle kontrollerle değil, otomatik alarm ile izlenmesi gerekir. Bu süreler replay garantisi değildir. Önce outbox kayıtlarının hâlâ durup durmadığını doğrulayın ve kayıp event'ler için ayrı replay planı hazırlayın. Slot veya connector silme/yeniden oluşturma kararı almadan önce veri etkisini değerlendirin.
