# Production operasyon notları

Bu dosya Coolify/GitHub Actions production çalışma düzenini özetler. Sıfırdan kurulum, kaynak ayarları ve ilk açılış adımları `COOLIFY-SERVICE-ROLLING-DEPLOYMENT-RUNBOOK.md` içindedir.

## Coolify ve CI/CD

- Coolify Git tabanlı Docker Compose kaynağı yalnız `docker-compose.infra.yaml` ile PostgreSQL, MongoDB, Redis, Kafka, Kafka Connect, Debezium init, Kafka UI ve Alloy servislerini yönetir.
- `config-server`, `eureka-server`, `api-gateway`, `user-service`, `debate-service`, `file-service` ve `notification-service` ayrı Coolify Docker Image kaynaklarıdır. GitHub Actions uygulamaları test eder, `docker/Dockerfile.runtime` ile ARM64 GHCR imajlarını `:main` ve commit SHA etiketleriyle yayınlar.
- Coolify Maven build yapmaz. Private GHCR paketlerinde Coolify sunucusuna yalnız `read:packages` yetkili registry credential tanımlanır.
- `COOLIFY_DEPLOY_ENABLED` repository variable'ı kurulum tamamlanana kadar `false` kalır. Kurulumdan sonra `true` yapılınca `main` push'larında workflow deploy eder.
- `docker-compose.infra.yaml`, `docker/init-scripts/`, `debezium/` ve `monitoring/alloy/` değişiklikleri infra Compose kaynağını tetikler. Uygulama kaynak değişikliği yalnız ilgili Docker Image kaynağını tetikler. Config Server ortak YAML değişikliği yedi uygulamayı yeniler; workflow önce Config Server'ı, gateway'i en son deploy eder.
- Coolify Git auto-deploy kapalıdır. Workflow deploy webhook'ları çağırır, deployment durumunu bekler ve hata olursa sıradaki kaynağa geçmez. Deploy-only ve read-only Coolify API token'ları ayrı tutulur.
- Production secret'ları ve runtime environment değerleri Git'e yazılmaz. Coolify kaynaklarında gerçek production değerleri tutulur; GitHub Environment `production` yalnız Actions için gerekli webhook/token secret'larını tutar.

## PostgreSQL ve kalıcı veriler

- user-service kendi PostgreSQL instance'ını ve `user_db` veritabanını kullanır.
- debate-service kendi PostgreSQL instance'ını ve `debate_db` veritabanını kullanır.
- file-service ile notification-service aynı PostgreSQL instance'ını paylaşır; `file_db` ve `notification_db` ayrı veritabanları, roller ve outbox publication'ları olarak kalır.
- Sıfırdan kurulumda `docker-compose.infra.yaml` named volume'ları yeni ve boş olur. `docker/init-scripts/` yalnız boş data directory ilk kez initialize edilirken çalışır.
- PostgreSQL, MongoDB ve medya bucket'ı için sunucudan bağımsız yedek ve geri yükleme planı bulunur. Redis cache source of truth değildir.
- Normal redeploy'da named volume'lar korunur. Production'da `docker compose down -v` kullanılmaz.

## Kafka ve Debezium

- Kafka container memory limiti 2 GiB'dir; broker restartında `kafka_data` volume'u korunur.
- `debezium-connector-init` production Compose tanımındaki inline script ve connector config'lerini kullanır; host bind mount gerekmez.
- İlk açılışta uygulama Flyway migration'ları `outbox_events` tablolarını oluşturduktan sonra `bash scripts/prepare-outbox-publications.sh` çalıştırılır. Dört connector ve task `RUNNING` olmadan event üreten public trafik açılmaz.
- Kafka UI production altyapı Compose kaynağının parçasıdır.

## Ağ, readiness ve gözlemlenebilirlik

- Infrastructure Compose ile yedi uygulama aynı Coolify destination Docker ağına bağlanır. Uygulama kaynaklarının `Network Aliases` değerleri servis DNS adlarıyla eşleşmelidir.
- Docker Image uygulamalarında host port mapping, sabit container name, consistent name veya sabit IP kullanılmaz; eski ve yeni container'ın aynı anda çalışması gerekir.
- Coolify sağlık kontrolü readiness endpoint'ini kullanır. Ortak Spring config graceful shutdown açar; deployment sırasında eski ve yeni sürüm kısa süre birlikte çalışabileceği için DB migration ve event değişiklikleri geriye uyumlu yapılır.
- Docker Compose uygulama düzeyinde rolling update sağlamaz. Docker Image rolling update de sıfır kesinti garantisi değildir; önce `file-service` pilotunda ağ, readiness ve paralel instance davranışı doğrulanır. Gateway ve WebSocket/STOMP doğrulaması en sona bırakılır.
- Alloy uygulama HTTP/Hikari/JVM metriklerini scrape eder, Docker loglarını toplar ve OTLP trace'lerini Grafana Cloud'a yollar. Cloud erişimleri Compose environment'ında tanımlanır; `DEPLOYMENT_ENVIRONMENT` varsayılanı `production`dır.

## Geri dönüş

- Uygulama deploy'u başarısızsa ilgili Docker Image kaynağında önceki başarılı imaj tag'ine geri dönülüp redeploy edilir. Normal sürümlerde `:main` kullanılır; GHCR commit SHA tag'i gerekirse Coolify Docker Image tag alanına yazılır.
- Kaynak değişikliğini geri alma yolu ilgili commit'i `main` üzerinde revert edip yeni `:main` imajını üretmektir.
- DB migration'ları eski ve yeni sürümle birlikte çalışacak şekilde expand/contract uygulanır. Geri dönüşten önce uygun DB yedeği alınır.
- Infra Compose deploy'ları Compose reconciliation kullanır ve rolling garanti etmez; PostgreSQL/Kafka değişiklikleri ayrıca bakım penceresi ve gözlemle yapılır.
