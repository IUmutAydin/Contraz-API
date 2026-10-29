# Production operations: hızlı başvuru

Bu sayfa repository'de tanımlı production çalışma biçimini özetler. Coolify kaynakları, shared variables, secret değerleri, destination/network, domains ve webhook URL'leri repository dışında tutulur; bu metin canlı panel durumunun kanıtı değildir. Kurulum ve taşıma için [Coolify production runbook](./COOLIFY-SERVICE-ROLLING-DEPLOYMENT-RUNBOOK.md), CDC için [Debezium runbook](../debezium/DEBEZIUM.md), telemetry için [Observability runbook](../observability/OBSERVABILITY.md) kullanın.

Recorded Coolify hedef adları project contraz-app, environment production, destination Contraz Production ve predefined network contraz-prod'dur. Canlı paneldeki değerleri her değişiklikten önce doğrulayın.

## Üretim topolojisi

- Infrastructure Compose: üç PostgreSQL instance'ı, MongoDB, Redis Open Source 8.10.3, tek broker Kafka ve Kafka Connect/Kafka UI.
- Alloy Compose: Prometheus scrape, Docker log collection ve OTLP trace alımı/Grafana Cloud aktarımı.
- CDC Bootstrap Compose: migration sonrası publication hazırlığı, dört Debezium connector kaydı ve sürekli connector/task healthcheck'i.
- Yedi ayrı Coolify Dockerfile application kaynağı: config-server, eureka-server, api-gateway, user-service, debate-service, file-service ve notification-service.
- Yalnız api-gateway public domain alır. Uygulama portları Coolify iç ağı üzerinden kullanılır.
- user-service ve debate-service PostgreSQL instance'larını ayırır. file-service ile notification-service shared PostgreSQL instance'ını fakat ayrı DB ve rolleri kullanır.
- PostgreSQL veritabanı adları Config Server JDBC ayarlarında sabittir: user_db, debate_db, file_db ve notification_db. Beklenen roller sırasıyla user_svc, debate_svc, file_svc ve notification_svc'dir.
- MongoDB, debate-service argument/chat belgelerini taşır. Redis 8 cache/presence ve Redis OM Search/JSON özelliklerini sağlar. Reaksiyon pending listesi Redis-first'tir ve mevcut kodda yalnızca debate tamamlanınca, iptal edilince veya depleted olunca MongoDB'ye flush edilir; periyodik 5 saniyelik flush kodda bulunmuyor. Bu yüzden Redis volume'u tümüyle atılabilir cache gibi değerlendirmeyin. S3 uyumlu bucket medya nesnelerini taşır.
- Compose PostgreSQL init script'leri yalnız boş volume'un ilk hazırlanmasında çalışır. Flyway migration'larını uygulamalar başlatır.

## Ağ ve erişim

Infra Compose'daki veritabanı ve yönetim portları yalnız sunucunun loopback adresine publish edilir:

| Kaynak | Host loopback | Container portu |
|---|---:|---:|
| PostgreSQL user | 15432 | 5432 |
| PostgreSQL debate | 15433 | 5432 |
| PostgreSQL shared | 15434 | 5432 |
| MongoDB | 17017 | 27017 |
| Redis | 16379 | 6379 |

Coolify shared variables bu portların değerlerini sağlar. İnternete bind etmeyin. DBA/IntelliJ bağlantısını SSH tunnel üzerinden sunucu loopback portuna yönlendirin. Kafka, Kafka Connect, Kafka UI ve Alloy için host port mapping'i veya public route yoktur.

Infra, Alloy ve CDC Compose kaynakları ile uygulama kaynakları aynı Coolify predefined contraz-prod ağına bağlanmalı; Network Aliases Compose servis isimleriyle eşleşmelidir. Alloy Compose, uygulamaların `http://alloy:4318/v1/traces` OTLP adresini korumak için `alloy` alias'ını bu ağa verir. Gateway dışında public domain tanımlamayın ve /actuator yollarını public router'dan hariç tutun. Gateway CORS config varsayılanı * olduğundan browser client kullanılıyorsa production allowlist'i açıkça belirleyin.

Infra Compose PostgreSQL init script'leri için repository-relative bind mount kullanır. Alloy resmi `grafana/alloy:v1.19.1` image'ını ve Compose top-level `configs` kaynağını kullanır; `alloy_config` içeriği `./monitoring/alloy/config.alloy` dosyasından gelir. CDC script ve connector JSON'ları custom bootstrap image'ına build sırasında kopyalanır.

## Otomatik dağıtım

- GitHub Actions main push'larında değişen servisleri derler/test eder, GHCR'a linux/arm64 image'larını hem main hem commit SHA tag'iyle yayımlar.
- Coolify Git auto-deploy kapalıdır. Main push'larında deploy'u repository variable COOLIFY_DEPLOY_ENABLED=true açar; false iken image build/push sürer, Coolify deploy edilmez.
- Elle başlatılan workflow_dispatch deploy seçeneği açıkça seçildiğinde COOLIFY_DEPLOY_ENABLED değerinden bağımsız deploy eder. Varsayılan `Build only` seçeneği deploy yapmaz.
- Push değişiklik karşılaştırması, en son başarılı main push workflow'undaki `deploy` job'unun da başarılı olmasını gerektirir. Deploy'u atlanan başarılı build run'ları karşılaştırma tabanını ilerletmez; sonraki deploy edilebilir push, son başarılı otomatik deploy'dan beri biriken değişiklikleri kapsar.
- docker-compose.infra.yaml veya docker/init-scripts değişikliği infra'yı, dört outbox producer servisini ve CDC bootstrap'ı hedefler. `docker-compose.alloy.yaml` veya `monitoring/alloy/` değişikliği yalnız Alloy resource'unu hedefler.
- Her docker-compose.infra.yaml değişikliği port veya limit ayarı olsa bile producer servislerini yeniden deploy eder. Infra değişiklikleri DB ve CDC etkisiyle planlanmalıdır.
- Webhook yanıtından deployment UUID'si alınır ve Coolify deployment API durumu izlenir. Hata/timeout sırayı durdurur. Workflow iptali aktif Coolify deployment'ını API üzerinden iptal etmeyi dener; Coolify'da sonucu doğrulayın.
- Workflow'da COOLIFY_CDC_BOOTSTRAP_RESOURCE_UUID veya fresh_install değişkeni yoktur. `workflow_dispatch` seçenekleri: `Build only` bütün Spring servis ve CDC bootstrap imajlarını yayımlar; `Build + deploy Spring services` yalnız uygulamaları deploy eder; `Platform: build CDC + deploy infra, CDC, Alloy` platform kaynaklarını deploy eder; `Full stack: build + deploy` tüm kaynakları deploy eder. Platform seçeneği mevcut DB migration'larının tamamlanmış olmasını gerektirir; boş kurulumda full stack kullanılmalıdır. Hiçbir seçenek volume silmez. Full stack sırası infra, Alloy, Spring servisleri, CDC ve API Gateway şeklindedir.
- Alloy uygulama servislerinden önce başlatılır; servisler OTLP trace'lerini `http://alloy:4318/v1/traces` adresine gönderir. Alloy'u önce hazır etmek başlangıç telemetrisinin alıcıya ulaşmasını sağlar.
- Actions'ın deployment API kontrolü tek başına servis health veya connector/task durum kontrolü değildir. Coolify healthcheck ve özellikle cdc-ready durumu ayrıca doğrulanmalıdır.

Gerekli GitHub repository variables: COOLIFY_URL ve COOLIFY_DEPLOY_ENABLED.

GitHub production Environment secrets: COOLIFY_TOKEN; COOLIFY_WEBHOOK_INFRA; COOLIFY_WEBHOOK_ALLOY; COOLIFY_WEBHOOK_CDC_BOOTSTRAP; COOLIFY_WEBHOOK_CONFIG_SERVER; COOLIFY_WEBHOOK_EUREKA_SERVER; COOLIFY_WEBHOOK_API_GATEWAY; COOLIFY_WEBHOOK_USER_SERVICE; COOLIFY_WEBHOOK_DEBATE_SERVICE; COOLIFY_WEBHOOK_FILE_SERVICE; COOLIFY_WEBHOOK_NOTIFICATION_SERVICE. COOLIFY_ORIGIN_IP yalnız sabit origin çözümlemesi gerekiyorsa eklenir.

Production runtime secret'ları Coolify Shared Variables'ta tutulur ve tüketen kaynaklara shared-reference ile bağlanır. GitHub production secrets yalnız Actions/Coolify deployment erişimi içindir. Kesin değişken envanteri runbook'tadır.

## Kalıcı veri ve sınırlar

- Production Compose volume'ları PostgreSQL, MongoDB, Kafka ve Alloy log pozisyonlarını taşır. Alloy volume'u kendi Compose resource'una aittir; resource ayrılırken eski pozisyon volume'u otomatik olarak aktarılmaz. Coolify resource/stack prefix'li gerçek volume adlarını envantere alın.
- Redis volume'u mevcut Coolify Compose kaynağında `redis_data:/data` olarak korunmalıdır. Redis 8.10.3 AOF `everysec` kullanır. Mevcut RDB-only veri AOF etkinleştirilerek doğrudan yeniden başlatılırsa eski anahtarlar kaybolabilir; veri kritik değilse bu kabul edilebilir, korunacaksa önce kontrollü RDB→AOF dönüşümü veya yedek/geri yükleme yapın. Compose volume key'ini veya resource'u değiştirmeyin.
- Kafka tek broker ve replication factor 1 ile çalışır; retention 168 saattir. Bu yapı HA veya tam event replay garantisi değildir.
- Database-aware backup, S3 bucket backup/versioning ve Coolify control plane backup repository'de otomatikleştirilmemiştir. Backup planı, şifreleme, saklama süresi, RPO/RTO ve restore provası production sahibinin sorumluluğundadır.
- Production'da docker compose down -v, docker volume prune veya Flyway clean çalıştırmayın.
- Uygulama image'ı önceki commit SHA tag'iyle geri alınabilir. Migration'lar eski/yeni uygulama sürümleriyle uyumlu hazırlanmalı; altyapı Compose deploy'larında rolling kesintisiz çalışma varsayılmamalıdır.
- Alloy mevcut tanımda host/cgroup kaynakları, Kafka lag ve PostgreSQL slot WAL metriklerini toplamaz. Grafana Cloud'da bu metrikler için alarm varmış gibi kabul etmeyin.
