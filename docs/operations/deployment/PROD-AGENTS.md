# Production operasyon notları

Bu dosya Coolify/GitHub Actions production çalışma düzenini özetler. Ayrıntılı ilk kurulum, geri dönüş ve kontrol listesi `roadmap/operations/coolify-cicd-resource-plan.md` içindedir.

## Çalışma düzeni

- Coolify Docker Compose kaynak uygulamasını yönetir. Java imajları GitHub Actions tarafından üretilip GHCR'a gönderilir.
- Coolify Maven build yapmaz. Compose servis başına GHCR `:main` imaj tag'ini kullanır; servis başına image-tag environment variable yoktur.
- Pull request'lerde değişen servislerin unit ve `*IT` testleri `scripts/dev.sh package-verify <service>` ile tek Maven çalıştırmasında çalışır. `main` push'unda aynı komut test edip JAR'ı paketler; ARM64 runtime imajları GHCR'a `:main` ve commit SHA tag'leriyle gönderilir.
- Deploy gerektiren `main` push'unda CI testleri ve imaj build/push işleri başarıyla bitince authenticated Coolify webhook'u otomatik çağrılır. Zorunlu işlerden biri hata verirse deploy çalışmaz. `production` environment secrets kapsamı için kullanılır; anında otomatik deploy için required-reviewer onayı kapalı olmalıdır.
- Coolify Git auto-deploy kapalı tutulur. GHCR private ise sunucuda `read:packages` credential tanımlanır.
- CI paketleri veya uygulama secrets'ları repo'ya yazılmaz. Coolify environment alanı `.env.example` örneklerinin yerine gerçek production değerlerini tutar.

## PostgreSQL sınırları

- user-service kendi PG instance'ını ve `user_db` veritabanını kullanır.
- debate-service kendi PG instance'ını ve `debate_db` veritabanını kullanır.
- file-service ile notification-service tek production PostgreSQL instance'ını paylaşır; `file_db` ve `notification_db` ayrı kalır. Her DB'nin uygulama rolü, Flyway şeması ve Debezium outbox publication'ı ayrıdır.
- İlk kurulum `postgres_shared_data` dahil boş named volume'larla yapılır; `docker/init-scripts/postgres-shared` ilk PostgreSQL başlangıcında `file_db` ve `notification_db` veritabanlarıyla rollerini oluşturur. Bu kurulumda eski PG volume'u veya DB içeriği taşınmaz.
- `/docker-entrypoint-initdb.d` yalnız boş PG data directory ilk kez initialize edilirken çalışır. Normal redeploy'da PostgreSQL named volume'ları korunur; `docker compose down -v` kullanılmaz.
- Veritabanı şema değişiklikleri servis Flyway migration'larıyla yapılır. Publication hazırlığı gerekiyorsa `bash scripts/prepare-outbox-publications.sh` kullanılır.
- `docker compose down -v` production'da kullanılmaz.

## Kafka ve Debezium

- Kafka container memory limiti 2 GiB'dir; Compose JVM heap argümanı vermez. Broker restartında `kafka_data` volume'u korunur.
- Notification connector ilk kurulumda `notification-outbox-connector`, `debezium_notification` slotu ve `dbz_notification_outbox_pub` publication'ı ile kaydedilir. Connector ve task'ları `RUNNING` olmadan event üreten ilk kullanıcı trafiği açılmaz.
- `debezium-connector-init` Compose servisi, Kafka Connect sağlıklı olduğunda `docker-compose.yaml` içindeki Compose config'lerinden script ve connector tanımlarını alarak kayıt yapar. Hostta bind mount dosyası gerekmez; container GitHub Actions build pipeline'ına eklenmemiştir.
- Kafka UI tanımı bu operasyon değişikliklerinin parçası değildir.

## Gözlemlenebilirlik

- Grafana UI ve telemetry storage Grafana Cloud'da çalışır. Host'ta yalnız Alloy collector bulunur.
- Alloy uygulama HTTP/Hikari/JVM metriklerini scrape eder, Docker loglarını toplar ve OTLP trace'lerini Cloud'a yollar.
- Cloud erişimleri Grafana Cloud endpoint/user değişkenleri ve `GRAFANA_ALLOY_SERVER_TOKEN` dahil Alloy secret'larıyla verilir. Alloy normal Compose deploy'unda başlar. Spring servisleri trace'leri Compose'taki Spring Boot `management.opentelemetry.tracing.export.otlp` ayarlarıyla Alloy'a yollar. `DEPLOYMENT_ENVIRONMENT` Loki log etiketi için `production` varsayılanını kullanır ve ayrıca tanımlanması gerekmez.
- Liveness healthcheck başarısızlığı Coolify için tek başına restart garantisi değildir. Coolify health monitoring/alert ve otomatik recovery politikası ayrıca doğrulanır.

## Geri dönüş

- Compose sabit `:main` tag'ini kullandığı için GHCR'daki SHA tag'i Compose'tan doğrudan seçilemez; servis başına image-tag environment variable yoktur. Uygulama rollback'i ilgili commit'i `main` üzerinde revert ederek yapılır; Actions geri alınmış kaynaktan yeni `:main` imajı üretir ve başarılı pipeline sonunda Coolify'a otomatik deploy eder. Tam olarak önceki SHA imajını seçmek mevcut akışta desteklenmez; bunun için Compose image referansının repoda geçici olarak SHA'ya çevrilip deploy edilmesi gerekir.
- File ve notification DB'leri `postgres-shared` içindeki ayrı logical DB'lerdir. Sıfırdan kurulumda eski DB volume cutover'ı yoktur; şema/deploy geri dönüşlerinden önce mevcut named volume için yedek alınır.
- Kafka heap/limit değişikliğinden sonra ilk 24 saat, sonra 7 gün `memory.peak`, `memory.events`, restart sayısı, Connect health, consumer lag ve event gecikmesi izlenir.
