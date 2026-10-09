# Production deployment and operations

Bu runbook, repository'deki production Compose tanımlarını ve GitHub Actions dağıtım akışını anlatır. Coolify proje ayarları, kaynak değişkenleri, domain'ler, destination ve webhook URL'leri Git'te tutulmaz. Bu nedenle aşağıdaki adımlar repo davranışını tanımlar; canlı Coolify panelinin mevcut durumunu ayrıca doğrulayın.

Kaynak dosyalar: [CI/CD workflow](../../../.github/workflows/ci-cd.yml), [değişiklik algılayıcı](../../../scripts/detect-changed-services.py), [infra Compose](../../../docker-compose.infra.yaml), [CDC Compose](../../../docker-compose.cdc-bootstrap.yaml), [Debezium operasyonu](../debezium/DEBEZIUM.md), [gözlemlenebilirlik](../observability/OBSERVABILITY.md).

## 1. Production mimarisi

| Kaynak | Çalışan bileşenler | Kalıcı veri ve rol |
|---|---|---|
| Infrastructure Compose | PostgreSQL user, debate ve shared; MongoDB; Redis Stack; Kafka; Kafka Connect; Kafka UI; Alloy | PostgreSQL ve MongoDB ana verileri; Kafka event akışı; Alloy gönderim konumları |
| CDC Bootstrap Compose | publication-init, connector-init, cdc-ready | Dört outbox publication'ını hazırlar, Debezium connector'larını kaydeder ve durumlarını izler |
| Docker Image kaynakları | config-server, eureka-server, api-gateway, user-service, debate-service, file-service, notification-service | GHCR'daki uygulama imajları; Coolify her servis için ayrı deploy ve healthcheck yürütür |
| S3 uyumlu nesne deposu | Profile picture ve Club banner nesneleri | Uygulama sunucusundan bağımsız nesne depolama |

Veritabanı sınırları:

- user-service, user PostgreSQL instance'ındaki user_db'yi kullanır.
- debate-service, ayrı debate PostgreSQL instance'ı ile MongoDB ve Redis'i kullanır.
- file-service ve notification-service aynı shared PostgreSQL instance'ında, ayrı file_db ve notification_db veritabanlarını kullanır.
- Redis cache, presence ve reaction verisi içindir; kalıcı ana veri kaynağı değildir.
- Kafka tek broker olarak çalışır. Compose topic retention süresi 168 saattir ve internal topic replication factor değeri 1'dir. Bu yapı broker yüksek erişilebilirliği sağlamaz.
- PostgreSQL init betikleri yalnızca boş data directory ilk kez hazırlanırken çalışır. Flyway şema migration'larını servis başlangıcında yürütür.

Production uygulama imajları GitHub Actions tarafından linux/arm64 için üretilir. Hedef Coolify sunucusunun ARM64 uyumlu olması gerekir. Uygulama imajları hem main hem commit SHA etiketi alır; geri dönüşte commit SHA etiketi daha belirgin ve sabittir.

## 2. Coolify kaynakları ve ağ

Production'da bir Git tabanlı Compose kaynağı olarak [docker-compose.infra.yaml](../../../docker-compose.infra.yaml), ayrı bir Git tabanlı Compose kaynağı olarak [docker-compose.cdc-bootstrap.yaml](../../../docker-compose.cdc-bootstrap.yaml) çalıştırılır. Yedi Spring servisi ayrı Docker Image kaynaklarıdır. Coolify Git auto-deploy kapalı tutulur; deployment'ı GitHub Actions webhook'ları başlatır.

Kaydedilmiş hedef adlandırma Coolify project contraz-app, environment production, destination Contraz Production ve predefined network contraz-prod şeklindedir. Infra Compose kaynağı Contraz Infrastructure Production, CDC kaynağı Contraz CDC Bootstrap olarak adlandırılır. Bunlar Coolify control plane'de tutulduğu için işlem öncesi canlı panelde doğrulanmalıdır.

Infra Compose, CDC Compose ve Docker Image kaynaklarını aynı production destination ve predefined Docker ağına bağlayın. Coolify panelinde container alias'larının aşağıdaki servis adlarıyla çözüldüğünü doğrulayın:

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
- Grafana Cloud Alloy: GRAFANA_CLOUD_PROMETHEUS_URL, GRAFANA_CLOUD_PROMETHEUS_USERNAME, GRAFANA_ALLOY_SERVER_TOKEN, GRAFANA_CLOUD_LOKI_URL, GRAFANA_CLOUD_LOKI_USERNAME, GRAFANA_CLOUD_OTLP_ENDPOINT, GRAFANA_CLOUD_OTLP_USERNAME.
- DEPLOYMENT_ENVIRONMENT production varsayılanını kullanır; farklı ortam etiketi istenirse override edilir.

Grafana Cloud adresleri ve kullanıcı kimlikleri stack'in kendi Details ekranından alınır. GRAFANA_ALLOY_SERVER_TOKEN bir secret olarak saklanır ve metrics, logs, traces yazma izinleriyle sınırlı olur. Secret boşsa Alloy container'ı başlayabilir ancak telemetry gönderimi çalışmaz.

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

### Docker Image uygulama kaynakları

Her Docker Image kaynağında ilgili runtime değişkenlerini Coolify'da açıkça tanımlayın. Compose fallback değerleri bu kaynaklara otomatik aktarılmaz.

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
- COOLIFY_DEPLOY_ENABLED: otomatik deployment için true; kurulum veya bakım sırasında false.

GitHub production Environment Secrets:

- COOLIFY_TOKEN: deployment webhook ve deployment durumu/iptal API çağrıları için deploy ve read yetkili token.
- COOLIFY_WEBHOOK_INFRA.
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
| monitoring/alloy/ | Infra ve CDC; uygulama servisleri değil |
| docker-compose.cdc-bootstrap.yaml, debezium/, CDC Dockerfile veya CDC script'leri | CDC |
| docker/Dockerfile.runtime veya scripts/dev.sh | Yedi uygulama servisi |
| Yalnız docs | Deployment hedefi yok |

Her docker-compose.infra.yaml değişikliği, yalnız port veya memory ayarı değişmiş olsa da, değişiklik algılayıcı tarafından veritabanı altyapı değişikliği kabul edilir. Workflow önce infra kaynağını deploy eder, sonra file, user, debate ve notification servislerini yeniden başlatarak Flyway migration'larını çalıştırır; en son CDC kaynağını deploy eder. Bu nedenle infra Compose değişiklikleri bakım penceresi ve DB/CDC doğrulamasıyla yayımlanmalıdır.

Deploy job yalnız COOLIFY_DEPLOY_ENABLED=true olduğunda çalışır. Bu değer false iken main push'ı test/package ve GHCR image yayınını yine yapabilir; Coolify deployment'ı yapılmaz. Coolify Git auto-deploy ayrıca kapalı olmalıdır, aksi halde webhook akışıyla çift deploy tetiklenebilir.

Actions deployment webhook'unu çağırır, yanıtındaki UUID ile Coolify API'den deployment durumunu 10 saniyede bir, en fazla yaklaşık 30 dakika sorgular. Deployment failed, error, cancel veya timeout olduğunda sıra durur. Workflow iptali aktif Coolify deployment'ını API üzerinden iptal etmeyi dener; işlemin tamamlandığını Coolify deployment görünümünden doğrulayın.

Sıralama:

1. Değişiklik varsa infrastructure Compose.
2. config-server, eureka-server ve değişen uygulama servisleri.
3. CDC bootstrap gerekiyorsa CDC Compose.
4. api-gateway değiştiyse gateway en son.

İlk kurulum için workflow_dispatch ekranında full_stack_deploy=true seçmek infra, bütün uygulamalar, CDC ve gateway sırasını zorlar. bootstrap_cdc=true, infra'yı deploy etmeden bütün uygulamaları, CDC'yi ve gateway'i deploy eder; altyapı zaten hazır olan kurulum için kullanılır. İkisi de volume silmez veya database'i sıfırlamaz. Workflow'da fresh_install isimli otomatik algılama yoktur; ilk kurulumun durumu named volume'ların gerçekten boş olup olmadığına bağlıdır. workflow_dispatch yalnız main dalından çalıştırılmalıdır.

Mevcut deploy script'i Coolify deployment API durumunu kontrol eder, ancak ayrı bir adımda her uygulamanın HTTP health endpoint'ini veya Debezium connector/task durumunu sorgulamaz. Compose healthcheck'leri ve cdc-ready servisi kendi durumlarını raporlar; özellikle ilk kurulumda Coolify panelinde cdc-ready healthy ve dört connector/task RUNNING olmadan public gateway trafiğini açmayın. Bu kontrolü workflow düzeyinde zorunlu hale getirmek ayrıca kod değişikliği gerektirir.

İlk kurulumda gateway domain/router'ını CDC ve smoke kontrolleri bitene kadar etkinleştirmeyin. Mevcut workflow sıralaması CDC deployment API durumunu bekler; cdc-ready health durumunu doğrudan poll etmez. Dedicated CDC-only workflow_dispatch seçeneği yoktur. bootstrap_cdc=true ile tekrar çalıştırma, infra'yı atlar ancak yedi uygulama kaynağını yeniden deploy edip ardından CDC ve gateway'e geçer.

## 5. İlk kurulum ve günlük yayın

### İlk kurulum

1. Coolify'da contraz-app project'inde production environment, ARM64 uyumlu server ve Contraz Production destination'ı doğrulayın. Infra ve CDC Compose kaynaklarını repository main dalına ve repository root içindeki doğru Compose dosyalarına bağlayın; predefined network adı contraz-prod olmalıdır.
2. Her iki Compose kaynağını aynı predefined Docker ağına bağlayın; servis alias'larının DNS çözümlemesini doğrulayın. Yedi uygulama için ayrı GHCR Docker Image kaynakları oluşturun ve GHCR private ise Coolify'a yalnız read:packages yetkili registry credential verin.
3. Shared variables oluşturup yalnız tüketen kaynaklarda bağlayın. Uygulama kaynaklarında Ports Exposes, RAM limiti, healthcheck ve network alias değerlerini doğrulayın. Public domain'i yalnız gateway'e verin ve /actuator yollarının public olmadığını kontrol edin.
4. Infra Compose'un bind mount'ları repository checkout'una bağlıdır: docker/init-scripts/postgres-user, docker/init-scripts/postgres-debate, docker/init-scripts/postgres-shared ve monitoring/alloy. Coolify'ın Compose çalışma dizininin repository root olduğundan ve container içindeki mount'larda gerçek dosyaların göründüğünden emin olun.
5. Coolify'da infra Compose Git auto-deploy kapalıyken ilk deployment'ı başlatın. Yeni named volume'larda init script'leri çalışmalı; PostgreSQL, MongoDB, Redis, Kafka, Kafka Connect ve Alloy healthcheck'lerini gözden geçirin.
6. PostgreSQL, MongoDB ve S3-compatible medya verisi için sunucu dışında şifreli yedek hedefi/takvimi ve geri yükleme prosedürü hazırlayın. Production trafiğinden önce geri yükleme provası yapın.
7. GitHub production environment secret'larını ve repository variables'ı tamamlayın. Önce COOLIFY_DEPLOY_ENABLED=false iken PR/Compose doğrulamasını ve image yayınını kontrol edin. Deployment açılacağı zaman variable'ı true yapın ve workflow_dispatch ile full_stack_deploy=true başlatın.
8. Workflow servisleri başlatıp Flyway migration'larını çalıştırır; publication-init dört public.outbox_events tablosunu bekler, publication/izinleri hazırlar; connector-init dört connector'ı kaydeder ve RUNNING durumunu bekler. Gateway deployment'ı CDC healthcheck'inden bağımsız olarak tamamlanabilir; domain/router'ı cdc-ready healthy ve uygulama smoke kontrolleri bitene kadar etkinleştirmeyin.
9. Gateway health, TLS, oturum açma, ana API akışları, debate WebSocket/STOMP, dosya yükleme ve public image URL'leri, notification akışı ve Grafana Cloud telemetrisini uçtan uca doğrulayın. Eureka'da dört uygulama servisi UP olmalı.

### Bind mount ve host taşıma

Infra Compose repository-relative bind mount kullanır. Host'a SSH ile elle kopyalanan dosyalar Git tarafından takip edilmez; yeni sunucuda, Coolify kaynağı yeniden oluşturulurken veya checkout dizini değişince kaybolabilir. Bu dosyaları production kaynağı olarak kabul etmeyin.

Coolify mount'ı boşsa deployment'ı başarılı varsaymayın. Compose dosyasının base directory/source path değerini ve Coolify'ın oluşturduğu çalışma dizinini doğrulayın. Kalıcı çözüm olarak init script'lerini ve Alloy config'ini versioned custom image içine kopyalamayı veya kurulu Coolify sürümünün desteklediği Compose config içerik mekanizmasını kullanmayı değerlendirin. Seçilen çözüm Git'e alınmalı ve CI'da doğrulanmalıdır. CDC script'leri ve connector JSON'ları ise docker/Dockerfile.cdc-bootstrap build'i sırasında imaj içine kopyalanır.

### Normal deployment sonrası kontrol

- Coolify deployment durumu başarılı olmalı; application Docker Image healthcheck'leri yeşil olmalı.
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

Coolify volume adı resource/stack prefix'i içerebilir. Yalnız Compose volume key'lerini değil, canlı mount'ın gerçek volume adını da kayıt altına alın. Canlı PostgreSQL/MongoDB volume'unu dosya kopyasıyla yedeklemek yerine DB-aware backup kullanın. Kafka'da 168 saat retention ve tek replica bulunması, consumer gecikmesi veya disk kaybında event replay garantisi vermez. Outbox cleanup user/debate/notification için 1 saat, file için 7 saat olarak yapılandırılmıştır.

Sunucu değişimi için güvenli sıra:

1. Deployment'ı ve public trafik değişikliklerini dondurun; çalışan commit SHA, Coolify kaynak envanteri, network aliases ve volume mount'larını kaydedin.
2. Dört PostgreSQL DB'sini, MongoDB'yi, gerekli Kafka verisini ve medya bucket'ını yedekleyin; Coolify control plane için desteklenen yedeği de alın. Yedeği yeni host'a erişilebilen ayrı bir konumda tutun.
3. Yeni ARM64 uyumlu host ve Coolify destination/network'i hazırlayın. Coolify kaynaklarını, shared variable bağlarını, webhook secrets'larını ve GHCR read credential'ını geri kurun. Bu ayarlar repository'den otomatik yeniden oluşmaz.
4. Veritabanı ve object storage verisini geri yükleyip uygulama rollerini ve DB adlarını doğrulayın. Var olan veriyi taşıyorsanız boş volume ile fresh install akışını çalıştırmayın; PostgreSQL init script'leri mevcut volume üzerinde yeniden çalışmaz.
5. Infra healthcheck'lerini, servis alias'larını ve backup/restore sonuçlarını doğrulayın. Ardından uygulamalar, CDC connector'ları ve en son public gateway trafiğini açın.
6. Domain/DNS'i ancak API, WebSocket, dosya ve event smoke testleri başarılı olduktan sonra yeni host'a yönlendirin. Eski host ve yedekler geri dönüş penceresi bitene kadar saklansın.

Production'da docker compose down -v, docker volume prune veya Flyway clean çalıştırmayın. Bu işlemler kalıcı veriyi silebilir. Schema değişikliklerini yeni Flyway migration'ı olarak ve eski/yeni uygulama sürümleriyle uyumlu expand/contract sırasıyla yayınlayın. Infra Compose'ta Kafka UI image'ı latest etiketi kullanır; bu mutable image yeni infra deployment'ında sürüm değiştirebilir. Üçüncü taraf image sürümlerini pin/digest ile sabitlemek için ayrı bir altyapı değişikliği planlayın.

## 7. Geri dönüş ve olay müdahalesi

| Sorun | İlk adım |
|---|---|
| Uygulama yeni sürümde healthcheck'i geçmiyor | Coolify deployment logunu inceleyin; uyumluysa önceki başarılı commit SHA imajına dönüp redeploy edin |
| Migration sonrası uygulama başlamıyor | DB backup ve migration loglarını kontrol edin; volume silmeyin. Eski uygulama sürümünün yeni şemayla uyumlu olup olmadığını doğrulamadan rollback yapmayın |
| CDC connector FAILED veya task RUNNING değil | [Debezium runbook](../debezium/DEBEZIUM.md) adımlarını izleyin; connector/slot silmeyin. CDC-only dispatch yoktur; bootstrap_cdc=true ile retry uygulama kaynaklarını da yeniden deploy eder |
| SSH tunnel connection refused | Sunucu loopback port mapping'ini, Compose deployment durumunu, IntelliJ remote portunu ve SSH kullanıcısının host erişimini doğrulayın; portu public interface'e açmayın |
| Alloy healthy ama Cloud'da veri yok | Grafana Cloud token scope, URL/kullanıcı eşleşmesi ve Alloy loglarını kontrol edin; healthcheck yalnız Alloy sürecinin hazır olduğunu kanıtlar |
| Compose infra deploy hatası | Compose değişikliği tüm stateful kaynakları etkileyebilir; Coolify loglarını ve volume bağlarını inceleyin, planlı bakım/redeploy kullanın |

Application image rollback'i immutable commit SHA tag'iyle yapılabilir. PostgreSQL/Kafka/MongoDB Compose deploy'larında uygulama kaynaklarındaki rolling update garantisi yoktur; database altyapısı için kesinti penceresi varsayın. Bir incident kapatılmadan önce connector/task, API smoke ve telemetry kontrollerini tekrar yap.
