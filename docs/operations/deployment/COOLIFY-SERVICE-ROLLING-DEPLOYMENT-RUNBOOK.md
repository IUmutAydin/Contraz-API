# Production deployment and operations

Bu runbook, repository'deki production Compose tanımlarını ve GitHub Actions dağıtım akışını anlatır. Coolify proje ayarları, kaynak değişkenleri, domain'ler, destination ve webhook URL'leri Git'te tutulmaz. Bu nedenle aşağıdaki adımlar repo davranışını tanımlar; canlı Coolify panelinin mevcut durumunu ayrıca doğrulayın.

Kaynak dosyalar: [CI/CD workflow](../../../.github/workflows/ci-cd.yml), [değişiklik algılayıcı](../../../scripts/detect-changed-services.py), [infra Compose](../../../docker-compose.infra.yaml), [Alloy Compose](../../../docker-compose.alloy.yaml), [CDC Compose](../../../docker-compose.cdc-bootstrap.yaml), [Debezium operasyonu](../debezium/DEBEZIUM.md), [gözlemlenebilirlik](../observability/OBSERVABILITY.md).

## 1. Production mimarisi

| Kaynak | Çalışan bileşenler | Kalıcı veri ve rol |
|---|---|---|
| Infrastructure Compose | PostgreSQL user, debate ve shared; MongoDB; Redis Open Source 8.10.3; Kafka; Kafka Connect; Kafka UI | PostgreSQL ve MongoDB ana verileri; Kafka event akışı |
| Alloy Compose | Grafana Alloy collector | Docker log pozisyonları; ayrı Alloy Compose volume'u |
| CDC Bootstrap Compose | publication-init, connector-init, cdc-ready | Dört outbox publication'ını hazırlar, Debezium connector'larını kaydeder ve durumlarını izler |
| Dockerfile application kaynakları | config-server, eureka-server, api-gateway, user-service, debate-service, file-service, notification-service | Her servis için ayrı Coolify build, deploy ve healthcheck; kaynak repository ve servis Dockerfile'ıdır |
| S3 uyumlu nesne deposu | Profile picture ve Club banner nesneleri | Uygulama sunucusundan bağımsız nesne depolama |

Veritabanı sınırları:

- user-service, user PostgreSQL instance'ındaki user_db'yi kullanır.
- debate-service, ayrı debate PostgreSQL instance'ı ile MongoDB ve Redis'i kullanır.
- file-service ve notification-service aynı shared PostgreSQL instance'ında, ayrı file_db ve notification_db veritabanlarını kullanır.
- Redis cache/presence yanında Redis OM Search/JSON verisini taşır. Redis-first reaksiyon pending listesi mevcut kodda yalnızca debate tamamlanınca, iptal edilince veya depleted olunca MongoDB'ye aktarılır; belgelerdeki 5 saniyelik scheduler mevcut kodda yoktur. Redis 8.10.3 AOF `everysec` kullanır ve yeni `app_redis_data:/data` volume'una bağlanır. Eski `redis_data` volume'u doğrulama bitene kadar silinmemelidir; yeni volume boş başlar.
- Kafka tek broker olarak çalışır. Compose topic retention süresi 168 saattir ve internal topic replication factor değeri 1'dir. Bu yapı broker yüksek erişilebilirliği sağlamaz.
- PostgreSQL init betikleri yalnızca boş data directory ilk kez hazırlanırken çalışır. Flyway şema migration'larını servis başlangıcında yürütür.

CI ayrıca uygulama imajlarını GitHub Actions ile linux/arm64 için GHCR'a yayımlar. Coolify'daki uygulama kaynakları Dockerfile tabanlıdır ve deploy webhook'u bu kaynakların yapılandırılmış Dockerfile build'ini başlatır. Alloy doğrudan `grafana/alloy:v1.19.1` resmi image'ını kullanır. Hedef Coolify sunucusunun ARM64 uyumlu olması gerekir.

## 2. Coolify kaynakları ve ağ

Production'da üç ayrı Git tabanlı Compose kaynağı çalıştırılır: [docker-compose.infra.yaml](../../../docker-compose.infra.yaml), [docker-compose.alloy.yaml](../../../docker-compose.alloy.yaml) ve [docker-compose.cdc-bootstrap.yaml](../../../docker-compose.cdc-bootstrap.yaml). Alloy official image kullanır; config, Compose'taki top-level `configs` kaydıyla repository dosyasından container'a aktarılır. Yedi Spring servisi ayrı Dockerfile application kaynaklarıdır. Coolify Git auto-deploy kapalı tutulur; deployment'ı GitHub Actions webhook'ları başlatır.

Kaydedilmiş hedef adlandırma Coolify project contraz-app, environment production, destination Contraz Production ve predefined network contraz-prod şeklindedir. Infra Compose kaynağı Contraz Infrastructure Production, Alloy kaynağı Contraz Alloy Production, CDC kaynağı Contraz CDC Bootstrap olarak adlandırılır. Bunlar Coolify control plane'de tutulduğu için işlem öncesi canlı panelde doğrulanmalıdır.

Infra, Alloy ve CDC Compose kaynaklarını ve Dockerfile application kaynaklarını aynı production destination ve predefined Docker ağına bağlayın. `docker-compose.alloy.yaml` bu ağı `contraz-prod` olarak external kullanır ve servise `alloy` alias'ı verir. Coolify panelinde container alias'larının aşağıdaki servis adlarıyla çözüldüğünü doğrulayın:

    postgres-user
    postgres-debate
    postgres-shared
    mongodb
    app-redis
    kafka
    kafka-connect
    alloy
    config-server
    eureka-server
    api-gateway
    user-service
    debate-service
    file-service
    notification-service

Yalnız api-gateway public domain alır. Diğer servislerin host port mapping'i ve public domain'i olmamalıdır. Gateway'in public router'ı /actuator yollarını dışarı açmamalıdır. Coolify UI'daki destination, network aliases, healthcheck ve router ayarları repository'den doğrulanamaz; her kaynakta ayrıca gözden geçirin.

### Yönetim bağlantı portları

Infra Compose, aşağıdaki host portlarını sunucunun yalnızca 127.0.0.1 loopback adresinde yayınlar. Bu portlar public IP'ye bind edilmez; SSH tünelinin sunucudaki hedef portları olarak kullanılır.

| Servis | Sunucu loopback portu | Container portu | Varsayılan veritabanı |
|---|---:|---:|---|
| PostgreSQL user | 15432 | 5432 | user_db |
| PostgreSQL debate | 15433 | 5432 | debate_db |
| PostgreSQL shared | 15434 | 5432 | file_db veya notification_db |
| MongoDB | 17017 | 27017 | debate-service verisi |
| Redis | 16379 | 6379 | debate-service cache/presence |

Port değerleri Coolify Compose ortamında ilgili *_SSH_PORT shared variable'larından alınır. PostgreSQL, MongoDB veya Redis portlarını 0.0.0.0'a bağlamayın ve firewall'da public ingress açmayın.

IntelliJ Database bağlantısında SSH tunnel kullanılıyorsa yerel tarafı sunucunun loopback portuna yönlendirin. Örneğin user_db için:

    ssh -L 15432:127.0.0.1:15432 SSH_USER@SERVER

IntelliJ'de veritabanı host'u localhost, yerel port 15432, database user_db ve rol user_svc olur. Debate için 15433/debate_db/debate_svc; shared PostgreSQL için 15434 portunda file_db/file_svc veya notification_db/notification_svc kullanılır. Connection refused durumunda önce infra kaynağının deploy edildiğini, port değişkeninin doğru bağlandığını ve sunucuda ilgili container port eşlemesinin etkin olduğunu doğrulayın. Otomasyon için sunucuya SSH bağlantısı kullanılmaz.

## 3. Production değişkenleri ve secret yönetimi

Production değerlerini Coolify Shared Variables bölümünde tek yerde tutun ve her kaynakta tükettiği anahtarı Coolify'ın shared-variable referans biçimiyle bağlayın. Örnek:

    POSTGRES_USER={{environment.POSTGRES_USER}}

Örnek değerleri veya secret'ları Git'e, image build arg'larına ya da GitHub loglarına koymayın. [.env.example](../../../.env.example) yalnız değişken adları ve geliştirme için örnek değerleri gösterir; production secret kaynağı değildir. Bir değişkenin shared olarak tanımlanması tek başına container'a aktarılmaz; ilgili Coolify kaynağında bağlandığını doğrulayın.

### Infrastructure Compose kaynağı

Compose içinde tüketilen değişkenler:

- PostgreSQL: POSTGRES_USER, POSTGRES_PASSWORD, POSTGRES_USER_DB, POSTGRES_USER_DB_PASSWORD, POSTGRES_DEBATE_DB, POSTGRES_DEBATE_DB_PASSWORD, POSTGRES_FILE_DB, POSTGRES_FILE_DB_USER, POSTGRES_FILE_DB_PASSWORD, POSTGRES_NOTIFICATION_DB, POSTGRES_NOTIFICATION_DB_USER, POSTGRES_NOTIFICATION_DB_PASSWORD, DEBEZIUM_DB_PASSWORD.
- MongoDB ve Redis: MONGO_USER, MONGO_PASSWORD, REDIS_PASSWORD.
- Kafka UI: KAFKA_UI_PASSWORD.
- Yönetim portları: POSTGRES_USER_SSH_PORT, POSTGRES_DEBATE_SSH_PORT, POSTGRES_SHARED_SSH_PORT, MONGO_SSH_PORT, REDIS_SSH_PORT.

Grafana Cloud adresleri ve kullanıcı kimlikleri stack'in kendi Details ekranından alınır. GRAFANA_ALLOY_SERVER_TOKEN bir secret olarak saklanır ve metrics, logs, traces yazma izinleriyle sınırlı olur. Gerekli Cloud değişkenlerinden biri eksikse Compose deploy'u değişken doğrulamasında durur; değer yanlış veya yetkisizse Alloy healthcheck'i geçse bile Cloud'a telemetry gönderilemeyebilir.

### Alloy Compose kaynağı

Coolify Developer view'a aşağıdaki satırları ekleyin. Bunlar yeni Alloy resource'unun kullandığı Cloud gönderim kimlik bilgilerini shared variables'tan alır:

    GRAFANA_CLOUD_PROMETHEUS_URL={{environment.GRAFANA_CLOUD_PROMETHEUS_URL}}
    GRAFANA_CLOUD_PROMETHEUS_USERNAME={{environment.GRAFANA_CLOUD_PROMETHEUS_USERNAME}}
    GRAFANA_ALLOY_SERVER_TOKEN={{environment.GRAFANA_ALLOY_SERVER_TOKEN}}
    GRAFANA_CLOUD_LOKI_URL={{environment.GRAFANA_CLOUD_LOKI_URL}}
    GRAFANA_CLOUD_LOKI_USERNAME={{environment.GRAFANA_CLOUD_LOKI_USERNAME}}
    GRAFANA_CLOUD_OTLP_ENDPOINT={{environment.GRAFANA_CLOUD_OTLP_ENDPOINT}}
    GRAFANA_CLOUD_OTLP_USERNAME={{environment.GRAFANA_CLOUD_OTLP_USERNAME}}
    DEPLOYMENT_ENVIRONMENT={{environment.DEPLOYMENT_ENVIRONMENT}}

`GRAFANA_ALLOY_SERVER_TOKEN` secret olarak işaretlenmelidir. `GRAFANA_CLOUD_LOKI_URL` tam push URL'si olmalı ve `/loki/api/v1/push` ile bitmelidir. `DEPLOYMENT_ENVIRONMENT` Compose'ta `production` varsayılanını kullanır; shared variable mevcutsa üstteki referansla bağlayın. `GOMEMLIMIT` Compose içinde `384MiB` olarak sabittir.

POSTGRES_USER_DB_USER ve POSTGRES_DEBATE_DB_USER uygulama ve CDC kaynaklarında kullanılır. Init SQL dosyaları ilk oluşturma sırasında bu iki rol için sırasıyla user_svc ve debate_svc adlarını kullanır; farklı rol adı seçilecekse init betikleri ve uygulama yapılandırması birlikte değiştirilmelidir.

Coolify Shared Variables değerleri bu kodla uyumlu olarak POSTGRES_USER_DB_USER=user_svc ve POSTGRES_DEBATE_DB_USER=debate_svc olmalıdır.

Config Server JDBC adreslerinde user_db, debate_db, file_db ve notification_db isimleri repository içinde sabittir. Bu yüzden Coolify'daki DB adı değişkenleri bu değerlerle eşleşmelidir. Beklenen rol eşleşmeleri user_db/user_svc, debate_db/debate_svc, file_db/file_svc ve notification_db/notification_svc şeklindedir; farklı ad kullanmak init SQL, CDC owner değişkenleri ve servis yapılandırmasının birlikte değiştirilmesini gerektirir.

### CDC Bootstrap Compose kaynağı

Aynı shared değerleri bu kaynağa bağlayın:

    POSTGRES_USER
    POSTGRES_PASSWORD
    POSTGRES_USER_DB
    POSTGRES_USER_DB_USER
    POSTGRES_DEBATE_DB
    POSTGRES_DEBATE_DB_USER
    POSTGRES_FILE_DB
    POSTGRES_FILE_DB_USER
    POSTGRES_NOTIFICATION_DB
    POSTGRES_NOTIFICATION_DB_USER

Database adları ve owner rolleri infra kaynağı ile aynı olmalıdır. DEBEZIUM_DB_PASSWORD bu kaynağa gerekmez; Kafka Connect worker ve PostgreSQL ilk kurulum betikleri kullanır. KAFKA_CONNECT_URL, CONNECTORS_DIR ve host mapping değişkenlerini bu Compose kaynağına eklemeyin; dosyada servis alias'ları veya image içi varsayılanlar kullanılır.

### Dockerfile uygulama kaynakları

Her Dockerfile application kaynağında doğru repository, Dockerfile yolu, build context ve runtime değişkenlerini Coolify'da açıkça tanımlayın. Compose fallback değerleri bu kaynaklara otomatik aktarılmaz.

| Kaynak | Runtime değişkenleri |
|---|---|
| config-server | SPRING_PROFILES_ACTIVE=native; POSTGRES_USER, POSTGRES_PASSWORD, JWT_SECRET, JWT_EXPIRATION, JWT_REFRESH_EXPIRATION, GATEWAY_SECRET, REDIS_PASSWORD, MONGO_USER, MONGO_PASSWORD, POSTGRES_USER_DB_PASSWORD, POSTGRES_DEBATE_DB_PASSWORD, POSTGRES_FILE_DB_PASSWORD, POSTGRES_NOTIFICATION_DB_USER, POSTGRES_NOTIFICATION_DB_PASSWORD, DEBEZIUM_DB_PASSWORD |
| eureka-server | SPRING_PROFILES_ACTIVE=prod; CONFIG_SERVER_URL=http://config-server:8888 |
| api-gateway | SPRING_PROFILES_ACTIVE=prod; CONFIG_SERVER_URL=http://config-server:8888; JWT_SECRET, JWT_EXPIRATION, GATEWAY_SECRET, REDIS_PASSWORD, SWAGGER_ENABLED=false, CORS_ALLOWED_ORIGINS; MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT=http://alloy:4318/v1/traces; MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_TRANSPORT=http |
| user-service | SPRING_PROFILES_ACTIVE=prod; CONFIG_SERVER_URL=http://config-server:8888; POSTGRES_USER_DB_USER, POSTGRES_USER_DB_PASSWORD, JWT_SECRET, JWT_EXPIRATION, JWT_REFRESH_EXPIRATION, GATEWAY_SECRET, RESEND_API_KEY, RESEND_API_URL, MAIL_FROM; ortak OTLP endpoint ve transport |
| debate-service | SPRING_PROFILES_ACTIVE=prod; CONFIG_SERVER_URL=http://config-server:8888; POSTGRES_DEBATE_DB_USER, POSTGRES_DEBATE_DB_PASSWORD, MONGO_USER, MONGO_PASSWORD, JWT_SECRET, JWT_EXPIRATION, JWT_REFRESH_EXPIRATION, GATEWAY_SECRET, REDIS_PASSWORD, LIVEKIT_URL, LIVEKIT_API_URL, LIVEKIT_API_KEY, LIVEKIT_API_SECRET, LIVEKIT_TOKEN_TTL_HOURS; ortak OTLP endpoint ve transport |
| file-service | SPRING_PROFILES_ACTIVE=prod; CONFIG_SERVER_URL=http://config-server:8888; POSTGRES_FILE_DB_USER, POSTGRES_FILE_DB_PASSWORD, GATEWAY_SECRET, STORAGE_ENDPOINT, STORAGE_ACCESS_KEY, STORAGE_SECRET_KEY, STORAGE_PROFILES_BUCKET, STORAGE_REGION, STORAGE_PATH_STYLE, STORAGE_AUTO_CREATE, STORAGE_PROFILES_PUBLIC_URL; STORAGE_PRESIGN_ENDPOINT yalnız public presign host'u STORAGE_ENDPOINT'ten farklıysa; ortak OTLP endpoint ve transport |
| notification-service | SPRING_PROFILES_ACTIVE=prod; CONFIG_SERVER_URL=http://config-server:8888; POSTGRES_NOTIFICATION_DB_USER, POSTGRES_NOTIFICATION_DB_PASSWORD, GATEWAY_SECRET, SWAGGER_ENABLED=false; ortak OTLP endpoint ve transport |

Her uygulama kaynağında Network Aliases servis adıyla eşleşmeli, internal port ve healthcheck yolu doğru olmalı; sabit container adı, sabit IP ve uygulama host port mapping'i vermeyin. Gateway'in public domain'i ve actuator engeli Coolify router ayarında doğrulanmalıdır. S3 bucket STORAGE_AUTO_CREATE=false iken önceden oluşturulmalı ve erişim bilgileri yalnız file-service'e verilmelidir.

Config Server production ayarında CORS_ALLOWED_ORIGINS varsayılanı * şeklindedir. Browser client için gerçek frontend origin allowlist'ini gateway runtime environment'ında açıkça verin; kullanılacak origin değerini deployment sahibi doğrulamalıdır. STORAGE_PRESIGN_ENDPOINT yalnız imzalı URL'nin istemciye dönen host'u storage endpoint'inden farklı olmalıysa gerekir.

### GitHub Actions ve Coolify kimlik bilgileri

Repository Variables:

- COOLIFY_URL: Coolify base URL.
- COOLIFY_DEPLOY_ENABLED: main push'larında otomatik deployment için true; false iken image build/push sürer fakat otomatik deploy yapılmaz. Elle seçilen workflow_dispatch deploy modları bu anahtardan bağımsızdır.

GitHub production Environment Secrets:

- COOLIFY_TOKEN: deployment webhook ve deployment durumu/iptal API çağrıları için deploy ve read yetkili token.
- COOLIFY_WEBHOOK_INFRA.
- COOLIFY_WEBHOOK_ALLOY.
- COOLIFY_WEBHOOK_CDC_BOOTSTRAP.
- COOLIFY_WEBHOOK_CONFIG_SERVER.
- COOLIFY_WEBHOOK_EUREKA_SERVER.
- COOLIFY_WEBHOOK_API_GATEWAY.
- COOLIFY_WEBHOOK_USER_SERVICE.
- COOLIFY_WEBHOOK_DEBATE_SERVICE.
- COOLIFY_WEBHOOK_FILE_SERVICE.
- COOLIFY_WEBHOOK_NOTIFICATION_SERVICE.
- COOLIFY_ORIGIN_IP isteğe bağlıdır; yalnız Actions'ın Coolify URL'sini çözümlemesi için sabit origin eşlemesi gerekiyorsa kullanılır.

Workflow deployment UUID'sini webhook yanıtından alır. COOLIFY_CDC_BOOTSTRAP_RESOURCE_UUID veya fresh_install değişkeni workflow'da kullanılmaz. Coolify'daki secret değerleri ve webhook URL'lerini güvenli ortamda tutun.

## 4. CI/CD davranışı

Workflow yalnız main push'larında deployment yapar; pull request'lerde ilgili servisler için package-verify çalıştırır ve değişen Compose dosyasını doğrular. Uygulama imajı paketleme/test adımından geçer, GHCR'a linux/arm64 için hem main hem commit SHA etiketiyle gönderilir. CDC kaynak dosyası değiştiğinde CDC bootstrap image'ı da aynı etiketlerle üretilir.

| Değişen yol | Otomatik hedef |
|---|---|
| Bir servis dizini | Yalnız o servis |
| config-server/src/main/resources/configs/ | Yedi uygulama servisi |
| docker-compose.infra.yaml veya docker/init-scripts/ | Infra, dört outbox producer servisi ve CDC |
| `docker-compose.alloy.yaml` veya `monitoring/alloy/` | Yalnız Alloy |
| docker-compose.cdc-bootstrap.yaml, debezium/, CDC Dockerfile veya CDC script'leri | CDC |
| docker/Dockerfile.runtime veya scripts/dev.sh | Yedi uygulama servisi |
| Yalnız docs | Deployment hedefi yok |

Her docker-compose.infra.yaml değişikliği, yalnız port veya memory ayarı değişmiş olsa da, değişiklik algılayıcı tarafından veritabanı altyapı değişikliği kabul edilir. Workflow önce infra kaynağını deploy eder, sonra file, user, debate ve notification servislerini yeniden başlatarak Flyway migration'larını çalıştırır; en son CDC kaynağını deploy eder. Bu nedenle infra Compose değişiklikleri bakım penceresi ve DB/CDC doğrulamasıyla yayımlanmalıdır.

Main push'ında deploy job yalnız COOLIFY_DEPLOY_ENABLED=true olduğunda Coolify'ı çağırır. Değer false iken test/package ve GHCR image yayını sürebilir. workflow_dispatch'ta deploy içeren bir modun açıkça seçilmesi manuel deploy talebidir ve bu değişkenden bağımsız çalışır; `Build only` deploy etmez. Push değişikliklerinin tabanı, son başarılı main push workflow'unda `deploy` job'unun başarıyla bitirdiği commit'tir; deploy'u atlanan başarılı build run'ları bu tabanı ilerletmez. Coolify Git auto-deploy ayrıca kapalı olmalıdır, aksi halde webhook akışıyla çift deploy tetiklenebilir.

Actions deployment webhook'unu çağırır, yanıtındaki UUID ile Coolify API'den deployment durumunu 10 saniyede bir, en fazla yaklaşık 30 dakika sorgular. Deployment failed, error, cancel veya timeout olduğunda sıra durur. Workflow iptali aktif Coolify deployment'ını API üzerinden iptal etmeyi dener; işlemin tamamlandığını Coolify deployment görünümünden doğrulayın.

Sıralama:

1. Değişiklik varsa infrastructure Compose.
2. Alloy değiştiyse Alloy Compose. Alloy servislerin trace göndereceği `alloy:4318` alıcısını önceden hazırlar.
3. config-server, eureka-server ve değişen uygulama servisleri.
4. CDC bootstrap gerekiyorsa CDC Compose; servis migration'larından sonra çalışır.
5. api-gateway değiştiyse gateway en son.

`workflow_dispatch` yalnız main dalından çalıştırılmalıdır. `Build only` Spring servisleri ve CDC bootstrap imajlarını GHCR'a yayımlar, deploy etmez. `Build + deploy Spring services` CI build/test adımından sonra Spring Dockerfile kaynaklarına webhook gönderir; gateway en son deploy edilir. `Deploy Dockerfile resources (skip CI build)` GitHub Actions image build adımını atlar ve Coolify kaynaklarını deploy eder; Dockerfile build'ini Coolify yürütür. `Platform: build CDC + deploy infra, CDC, Alloy` CDC bootstrap imajını üretip bu üç platform kaynağını deploy eder; servis migration'ları önceden tamamlanmış olmalıdır. `Full stack: build + deploy` infra, Alloy, tüm Spring servisleri, CDC ve en son gateway'i deploy eder. Infra ve Alloy hazır image kullanır. Bu seçenekler volume silmez veya database'i sıfırlamaz. Workflow'da fresh_install otomatik algılaması yoktur.

### Mevcut Alloy kaynağından geçiş

İlk ayrıştırma commit'inde hem `docker-compose.infra.yaml` içinden eski Alloy servisi kaldırılır hem yeni Alloy Compose kaynağı eklenir. Değişiklik algılayıcı aynı push'ta infra'yı ve Alloy'u hedefler; workflow önce infra'yı, hemen ardından Alloy'u deploy eder. Bu sırada eski ve yeni Alloy'un aynı anda log ve metric scrape etmemesi için tek seferlik geçişi planlı yapın. Infra deploy'u Coolify Compose kaynağını yeniden yarattığından mevcut infra bileşenleri de yeniden başlayabilir; deploy için bakım aralığı ayırın. Sonraki Alloy config değişiklikleri otomatik değişiklik algılama üzerinden yalnız Alloy kaynağını deploy eder.

Mevcut deploy script'i Coolify deployment API durumunu kontrol eder, ancak ayrı bir adımda her uygulamanın HTTP health endpoint'ini veya Debezium connector/task durumunu sorgulamaz. Compose healthcheck'leri ve cdc-ready servisi kendi durumlarını raporlar; özellikle ilk kurulumda Coolify panelinde cdc-ready healthy ve dört connector/task RUNNING olmadan public gateway trafiğini açmayın. Bu kontrolü workflow düzeyinde zorunlu hale getirmek ayrıca kod değişikliği gerektirir.

İlk kurulumda gateway domain/router'ını CDC ve smoke kontrolleri bitene kadar etkinleştirmeyin. Mevcut workflow sıralaması CDC deployment API durumunu bekler; cdc-ready health durumunu doğrudan poll etmez. Dedicated CDC-only workflow_dispatch seçeneği yoktur. CDC'yi tekrar çalıştırmak için `Platform: build CDC + deploy infra, CDC, Alloy` infra ve Alloy'u da redeploy eder; production etkisini önceden değerlendirin.

## 5. İlk kurulum ve günlük yayın

### İlk kurulum

1. Coolify'da contraz-app project'inde production environment, ARM64 uyumlu server ve Contraz Production destination'ı doğrulayın. Infra, Alloy ve CDC Compose kaynaklarını repository main dalına ve repository root içindeki sırasıyla `docker-compose.infra.yaml`, `docker-compose.alloy.yaml` ve `docker-compose.cdc-bootstrap.yaml` dosyalarına bağlayın; predefined network adı contraz-prod olmalıdır.
2. Üç Compose kaynağını aynı predefined Docker ağına bağlayın; servis alias'larının DNS çözümlemesini doğrulayın. Alloy resource adını Contraz Alloy Production, webhook secret'ını `COOLIFY_WEBHOOK_ALLOY` yapın. Yedi uygulama için ayrı Dockerfile application kaynakları oluşturun; servis Dockerfile'ını, build context'i ve exposed port'u doğrulayın.
3. Shared variables oluşturup yalnız tüketen kaynaklarda bağlayın. Uygulama kaynaklarında Ports Exposes, RAM limiti, healthcheck ve network alias değerlerini doğrulayın. Public domain'i yalnız gateway'e verin ve /actuator yollarının public olmadığını kontrol edin.
4. Infra Compose'un repository-relative bind mount'ları yalnız `docker/init-scripts/postgres-user`, `docker/init-scripts/postgres-debate` ve `docker/init-scripts/postgres-shared` içindir. Alloy config'i `docker-compose.alloy.yaml` içindeki top-level `configs` bölümünde `./monitoring/alloy/config.alloy` kaynağıyla tanımlıdır; image build gerekmez.
5. Üç Compose kaynağında da Git auto-deploy kapalıyken önce infra'yı, sonra Alloy'u deploy edin. Yeni named volume'larda PostgreSQL init script'leri çalışmalı; Alloy healthcheck'i dahil her kaynağın durumunu Coolify'da gözden geçirin.
6. PostgreSQL, MongoDB ve S3-compatible medya verisi için sunucu dışında şifreli yedek hedefi/takvimi ve geri yükleme prosedürü hazırlayın. Production trafiğinden önce geri yükleme provası yapın.
7. GitHub production environment secret'larını ve repository variables'ı tamamlayın. Main push'larında otomatik deploy'u kapalı tutarken PR/Compose doğrulamasını ve image yayınını kontrol etmek için COOLIFY_DEPLOY_ENABLED=false kullanın. İlk kurulumu workflow_dispatch'ta `Full stack: build + deploy` seçerek başlatın; bu açık manuel talep için variable'ı true yapmanız gerekmez. Sonraki push'larda otomatik deploy istendiğinde variable'ı true yapın.
8. Workflow servisleri başlatıp Flyway migration'larını çalıştırır; publication-init dört public.outbox_events tablosunu bekler, publication/izinleri hazırlar; connector-init dört connector'ı kaydeder ve RUNNING durumunu bekler. Gateway deployment'ı CDC healthcheck'inden bağımsız olarak tamamlanabilir; domain/router'ı cdc-ready healthy ve uygulama smoke kontrolleri bitene kadar etkinleştirmeyin.
9. Gateway health, TLS, oturum açma, ana API akışları, debate WebSocket/STOMP, dosya yükleme ve public image URL'leri, notification akışı ve Grafana Cloud telemetrisini uçtan uca doğrulayın. Eureka'da dört uygulama servisi UP olmalı.

### Bind mount ve host taşıma

Infra Compose PostgreSQL init script'leri için repository-relative bind mount kullanır. Alloy config'i `docker-compose.alloy.yaml` içindeki top-level `configs` tanımıyla `./monitoring/alloy/config.alloy` dosyasından sağlanır. Host'a elle kopyalanan dosyalar Git tarafından takip edilmez; yeni sunucuda veya Coolify kaynağı yeniden oluşturulurken kaybolabilir. Alloy config'i Coolify repository checkout'unda tutulmalı, host'a SSH ile kopyalanmamalıdır.

Coolify deployment'ı başarılı görünse bile Alloy config dosyasının Compose `configs` girdisiyle container'a ulaştığını ve Alloy'un `healthy` olduğunu doğrulayın. CI ayrıca `monitoring/alloy/config.alloy` dosyasının repository'de bulunduğunu kontrol eder. CDC script'leri ve connector JSON'ları `docker/Dockerfile.cdc-bootstrap` build'i sırasında image içine kopyalanır.

### Normal deployment sonrası kontrol

- Coolify deployment durumu başarılı olmalı; Dockerfile application healthcheck'leri yeşil olmalı.
- API gateway dışından /actuator erişimi kapalı olmalı.
- Eureka servis kayıtları: USER-SERVICE, DEBATE-SERVICE, FILE-SERVICE, NOTIFICATION-SERVICE.
- PostgreSQL bağlantı havuzları, MongoDB erişimi, Redis bağlantısı ve Kafka consumer lag'i ayrıca incelenmeli; app readiness bunların tümünü garanti etmez.
- CDC değişikliğinde cdc-ready healthcheck ve dört connector/task durumu ayrıca doğrulanmalı.
- Grafana Cloud'da HTTP/JVM/Hikari metrikleri, container logları ve trace'ler incelenmeli. Host/cgroup CPU-RAM, Kafka lag ve PostgreSQL replication-slot WAL metrikleri mevcut Alloy tanımında yoktur; bu veriler için ayrı exporter/collector ve alarm gerekir.
- Coolify deployment loglarını, GitHub Actions sonuçlarını ve immutable commit SHA imajını kayıt altına alın.

## 6. Kalıcı veriler, backup ve server migration

Repository'de otomatik backup işi tanımlı değildir. Production sahibinin backup kapsamı, saklama süresi, şifreleme, RPO/RTO ve restore test sıklığını belirlemesi gerekir.

| Veri | Korunması gereken kaynak |
|---|---|
| user_db, debate_db, file_db, notification_db | PostgreSQL logical backup veya tutarlı DB-aware snapshot |
| Debate argument/chat belgeleri | MongoDB backup |
| Profil resmi ve Club banner nesneleri | S3-compatible bucket backup/versioning |
| Kafka event/connector internal topics | Kafka volume ve retention politikası; tek broker yedek/HA değildir |
| Coolify control plane | Coolify'ın desteklenen backup yöntemiyle proje/kaynak/server/destination/environment metadata; secret'ları güvenli ve şifreli yedekleyin |
| Redis ve Alloy | Redis cache yeniden kurulabilir; Alloy pozisyon volume'u kaybolunca log ingest yeniden başlayabilir |

Coolify volume adı resource/stack prefix'i içerebilir. Yalnız Compose volume key'lerini değil, canlı mount'ın gerçek volume adını da kayıt altına alın. Canlı PostgreSQL/MongoDB volume'unu dosya kopyasıyla yedeklemek yerine DB-aware backup kullanın. Kafka'da 168 saat retention ve tek replica bulunması, consumer gecikmesi veya disk kaybında event replay garantisi vermez. Outbox cleanup user/notification için 1 saat, debate için 24 saat, file için 7 saat olarak yapılandırılmıştır; debate DB'de Debezium connector lag alarmı zorunludur çünkü lag 24 saati aşarsa silinen outbox kayıtları kalıcı event kaybıdır.

Sunucu değişimi için güvenli sıra:

1. Deployment'ı ve public trafik değişikliklerini dondurun; çalışan commit SHA, Coolify kaynak envanteri, network aliases ve volume mount'larını kaydedin.
2. Dört PostgreSQL DB'sini, MongoDB'yi, gerekli Kafka verisini ve medya bucket'ını yedekleyin; Coolify control plane için desteklenen yedeği de alın. Yedeği yeni host'a erişilebilen ayrı bir konumda tutun.
3. Yeni ARM64 uyumlu host ve Coolify destination/network'i hazırlayın. Coolify kaynaklarını, shared variable bağlarını, webhook secrets'larını ve CDC Bootstrap Compose için gerekliyse GHCR read credential'ını geri kurun. Bu ayarlar repository'den otomatik yeniden oluşmaz.
4. Veritabanı ve object storage verisini geri yükleyip uygulama rollerini ve DB adlarını doğrulayın. Var olan veriyi taşıyorsanız boş volume ile fresh install akışını çalıştırmayın; PostgreSQL init script'leri mevcut volume üzerinde yeniden çalışmaz.
5. Infra healthcheck'lerini, servis alias'larını ve backup/restore sonuçlarını doğrulayın. Ardından uygulamalar, CDC connector'ları ve en son public gateway trafiğini açın.
6. Domain/DNS'i ancak API, WebSocket, dosya ve event smoke testleri başarılı olduktan sonra yeni host'a yönlendirin. Eski host ve yedekler geri dönüş penceresi bitene kadar saklansın.

Production'da docker compose down -v, docker volume prune veya Flyway clean çalıştırmayın. Bu işlemler kalıcı veriyi silebilir. Schema değişikliklerini yeni Flyway migration'ı olarak ve eski/yeni uygulama sürümleriyle uyumlu expand/contract sırasıyla yayınlayın. Infra Compose'ta Kafka UI image'ı latest etiketi kullanır; bu mutable image yeni infra deployment'ında sürüm değiştirebilir. Üçüncü taraf image sürümlerini pin/digest ile sabitlemek için ayrı bir altyapı değişikliği planlayın.

## 7. Geri dönüş ve olay müdahalesi

| Sorun | İlk adım |
|---|---|
| Uygulama yeni sürümde healthcheck'i geçmiyor | Coolify deployment logunu inceleyin; uyumluysa önceki başarılı Dockerfile deployment'ına dönün veya önceki commit'i redeploy edin |
| Migration sonrası uygulama başlamıyor | DB backup ve migration loglarını kontrol edin; volume silmeyin. Eski uygulama sürümünün yeni şemayla uyumlu olup olmadığını doğrulamadan rollback yapmayın |
| CDC connector FAILED veya task RUNNING değil | [Debezium runbook](../debezium/DEBEZIUM.md) adımlarını izleyin; connector/slot silmeyin. CDC-only dispatch yoktur; `Platform: build CDC + deploy infra, CDC, Alloy` retry sırasında infra ve Alloy'u da yeniden deploy eder |
| SSH tunnel connection refused | Sunucu loopback port mapping'ini, Compose deployment durumunu, IntelliJ remote portunu ve SSH kullanıcısının host erişimini doğrulayın; portu public interface'e açmayın |
| Alloy healthy ama Cloud'da veri yok | Grafana Cloud token scope, URL/kullanıcı eşleşmesi ve Alloy loglarını kontrol edin; healthcheck yalnız Alloy sürecinin hazır olduğunu kanıtlar |
| Compose infra deploy hatası | Compose değişikliği tüm stateful kaynakları etkileyebilir; Coolify loglarını ve volume bağlarını inceleyin, planlı bakım/redeploy kullanın |

Dockerfile application rollback'i önceki başarılı Coolify deployment'ı veya önceki commit redeploy edilerek yapılır. PostgreSQL/Kafka/MongoDB Compose deploy'larında uygulama kaynaklarındaki rolling update garantisi yoktur; database altyapısı için kesinti penceresi varsayın. Bir incident kapatılmadan önce connector/task, API smoke ve telemetry kontrollerini tekrar yap.
