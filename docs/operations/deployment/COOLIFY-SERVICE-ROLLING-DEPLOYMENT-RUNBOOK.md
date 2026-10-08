# Contraz için Coolify temiz kurulum: servis bazlı rolling deployment

Bu runbook önceki Coolify kaynaklarını veya Docker volume'larını kullanmadan, yeni bir Coolify projesini sıfırdan kurmak içindir. İlk kurulumda tüm veritabanları yeni ve boş başlar.

## Hedef düzen

- GitHub Actions değişen servisi test eder, GHCR imajını üretir ve yalnız o Coolify kaynağını deploy eder.
- PostgreSQL, MongoDB, Redis, Kafka, Kafka Connect, Kafka UI ve Alloy tek bir Git tabanlı Coolify Compose kaynağında çalışır. CDC publication ve connector hazırlığı ayrı bir Git tabanlı Compose kaynağında, servis migration'larından sonra çalışır.
- Yedi Spring servisi ayrı **Docker Image** uygulamaları olur. Coolify GHCR'dan imajı çeker; bu kaynaklarda Git checkout veya Dockerfile build yapılmaz.
- Coolify Compose deployment'ları uygulama seviyesinde rolling update yapmaz. Rolling update'i Docker Image kaynakları sağlar; yeni container sağlık kontrolünü geçince eskisi kaldırılır. Bu davranış sıfır kesintiyi garanti etmez; uygulama aynı anda iki sürüm çalışmasına dayanmalı.

## Kurulum ilerleme durumu

- Coolify projesi `contraz-app`, ortamı `production`; kaynak `contraz-coolify-prod` GitHub App'i üzerinden `IUmutAydin/Contraz-API` deposuna bağlandı. GitHub App kurulumunda yalnız bu depo seçildi ve Preview Deployments kapalı.
- `Contraz Infrastructure` kaynağının `/docker-compose.infra.yaml` yolu GitHub `main` üzerinde bulunmadı ve `Docker Compose file not found` hatası verdi. `Contraz Infrastructure Production` adıyla `Contraz Production` destination'ına klonlandı; `Connect To Predefined Network` açık. Klon da aynı Compose dosyası `main` dalına alınana kadar deploy edilemez. İlk kaynak varsayılan `coolify` destination'ında bırakıldı.
- `Contraz Production` destination'ı `localhost` sunucusunda `contraz-prod` Docker ağıyla oluşturuldu. Destination kaynak listesinde `Contraz Infrastructure Production` ve yedi yeni Docker Image uygulaması doğrulandı. Hiçbiri deploy edilmedi; mevcut diğer kaynaklar ve volume'lar korunuyor.
- Yedi yeni Docker Image kaynağı (`Contraz Config Server`, `Contraz Eureka Server`, `Contraz API Gateway`, `Contraz User Service`, `Contraz Debate Service`, `Contraz File Service`, `Contraz Notification Service`) `contraz-prod` destination'ında oluşturuldu. GHCR `:main` imaj adları, iç portlar ve ağ alias'ları girildi; otomatik public domain alanları boşaltıldı.
- Yedi serviste HTTP healthcheck etkin. Config Server `/actuator/health`; Eureka ve Gateway `/actuator/health/readiness`; uygulama servisleri `/api/v1/actuator/health/readiness` yollarını kendi iç portlarından kontrol eder. Tümünde 240 saniye başlangıç süresi, 10 saniye interval/timeout ve 30 retry var. Stop Grace Period 60 saniye. Readiness endpoint'leri Spring uygulama durumunu bildirir; harici DB/Redis/Mongo/S3 bağlantıları readiness gruplarına eklenmemiştir.
- Altyapı Compose healthcheck'leri PostgreSQL, MongoDB, Redis, Kafka, Kafka Connect ve Alloy'u denetler. File Service ilk kurulum pilotunda S3 işlemiyle, diğer servislerin DB/event akışları smoke check ve izlemeyle ayrıca doğrulanır.
- Uygulama bellek limitleri: Config Server ve Eureka `256m`; Gateway, User, File ve Notification `512m`; Debate `1g`. Sunucudaki mevcut proxy `api.contraz.app` adresini `api-gateway:8080`'e yönlendiriyor; mevcut kuralda `/actuator` yolu hariç tutulmuyor. Dış trafik açılmadan önce proxy kuralına `!PathPrefix(`/actuator`)` eklenmeli.
- Henüz deploy başlatılmadı. Yerel Compose/workflow değişiklikleri GitHub `main` üzerinde değil; GHCR `:main` imajlarının da Actions tarafından yayınlanması gerekiyor.

| Coolify görünen adı / servis kimliği | GHCR imajı | İç port | Network alias | Health check yolu | RAM limiti | Public domain |
|---|---|---:|---|---|---:|---|
| `Contraz Config Server` (`config-server`) | `contraz-app-config-server` | 8888 | `config-server` | `/actuator/health` | 256 MB | Yok |
| `Contraz Eureka Server` (`eureka-server`) | `contraz-app-eureka-server` | 8761 | `eureka-server` | `/actuator/health/readiness` | 256 MB | Yok |
| `Contraz API Gateway` (`api-gateway`) | `contraz-app-api-gateway` | 8080 | `api-gateway` | `/actuator/health/readiness` | 512 MB | `https://api.contraz.app` |
| `Contraz User Service` (`user-service`) | `contraz-app-user-service` | 8081 | `user-service` | `/api/v1/actuator/health/readiness` | 512 MB | Yok |
| `Contraz Debate Service` (`debate-service`) | `contraz-app-debate-service` | 8088 | `debate-service` | `/api/v1/actuator/health/readiness` | 1 GB | Yok |
| `Contraz File Service` (`file-service`) | `contraz-app-file-service` | 8082 | `file-service` | `/api/v1/actuator/health/readiness` | 512 MB | Yok |
| `Contraz Notification Service` (`notification-service`) | `contraz-app-notification-service` | 8090 | `notification-service` | `/api/v1/actuator/health/readiness` | 512 MB | Yok |

Tam imaj adı `ghcr.io/iumutaydin/<imaj son eki>:main` olur. Mevcut eski `debate-app-*` GHCR paketleri korunur; yeni `contraz-app-*` paketleri güncellenmiş Actions workflow'u imaj yayımladığında oluşur. Actions ayrıca commit SHA tag'i yayınlar; geri dönüşte bu tag kullanılabilir. Actions `linux/arm64` imajı ürettiği için Coolify deployment sunucusunun ARM64 olduğunu doğrula.

## Healthcheck ve servis bağımlılıkları

| Servis | Gerekli hazır olma koşulu | Deployment davranışı |
|---|---|---|
| Infrastructure Compose | PostgreSQL `pg_isready`, MongoDB ping, Redis `PING`, Kafka broker API, Kafka Connect HTTP, Alloy readiness | Kafka Connect, Kafka sağlıklı olduktan sonra başlar. Kafka UI Kafka ve Kafka Connect'i sağlıklı bekler. |
| CDC Bootstrap Compose | `publication-init` ve `connector-init` başarıyla tamamlanır; healthcheck sonrasında connector ve tüm task'lar için `RUNNING` durumunu izler | Actions yalnız CDC veya infra dosyaları değiştiğinde bu kaynağı deploy eder; gateway'den önce Coolify API'deki `running:healthy` durumunu bekler. |
| Config Server | HTTP `/actuator/health` | İlk uygulama kaynağı olarak açılır; config dosyalarını sunmadan sonraki servisler başlatılmaz. |
| Eureka Server | `/actuator/health/readiness` | Config Server'dan sonra açılır; uygulamalar deploy edilmeden önce hazır olması beklenir. |
| API Gateway | `/actuator/health/readiness` uygulama durumunu denetler; çalışma için Redis ve Eureka gerekir | Uygulama servislerinden sonra açılır; public trafik en son yönlendirilir. |
| User Service | `/api/v1/actuator/health/readiness` uygulama durumunu denetler; çalışma için PostgreSQL ve Kafka gerekir | Config Server ve Eureka'dan sonra deploy edilir. DB migration başlangıçta bağlantıyı doğrular; Kafka event tüketimi asenkrondur. |
| Debate Service | `/api/v1/actuator/health/readiness` uygulama durumunu denetler; PostgreSQL, MongoDB, Redis ve Kafka gerekir | Config Server ve Eureka'dan sonra deploy edilir. DB/Redis/Mongo erişimi ve Kafka event akışı ayrıca doğrulanır. |
| File Service | `/api/v1/actuator/health/readiness` uygulama durumunu denetler; PostgreSQL, S3 ve Kafka gerekir | Config Server ve Eureka'dan sonra deploy edilir; ilk deploy'da S3 erişimi smoke check edilir. |
| Notification Service | `/api/v1/actuator/health/readiness` uygulama durumunu denetler; PostgreSQL ve Kafka gerekir | Config Server ve Eureka'dan sonra deploy edilir. Kafka kesintisi bildirim gecikmesi oluşturur. |

`depends_on: condition: service_healthy` yalnız aynı Compose projesindeki ilk başlatma sırasını bekletir. Production'da altyapı ile yedi Docker Image kaynağı ayrı olduğundan aralarında Compose `depends_on` kullanılamaz. GitHub Actions infra değişikliğinde önce infra webhook'unu çağırıp deployment sonucunu bekler. `docker-compose.infra.yaml` veya `docker/init-scripts/` değiştiyse ardından dört outbox producer servisini (`file-service`, `user-service`, `debate-service`, `notification-service`) deploy ederek Flyway migration'larını çalıştırır; sonra CDC bootstrap'ı yürütür. Diğer değişen uygulamalar sırayla deploy edilir ve gateway en sona bırakılır. Her deployment `finished` olmadan sıradakine geçilmez; başarısızlıkta sıra durur. CDC bootstrap healthcheck'i ilk başarıdan sonra connector/task durumlarını da izler. Uygulamalardaki zorunlu Config Server import'u erişim yoksa başlangıcı başarısız kılar. Uygulama readiness healthcheck'i harici DB/Redis/Mongo/S3 bağlantılarını kanıtlamaz; ilk kurulum smoke check'leri ve runtime monitoring gerekir. Workflow dışındaki elle başlatma ve sunucu yeniden açılışlarında servislerin doğru sırada açılması ayrıca sağlanmalıdır.

## 1. GitHub deposunu ve CI/CD'yi hazırla

1. Production kaynakları [`docker-compose.infra.yaml`](../../../docker-compose.infra.yaml) (altyapı) ve [`docker-compose.cdc-bootstrap.yaml`](../../../docker-compose.cdc-bootstrap.yaml) (publication/connector hazırlığı) olsun. Mevcut [`docker-compose.yaml`](../../../docker-compose.yaml) yerel/tam yığın kullanımı için kalır. [`scripts/detect-changed-services.py`](../../../scripts/detect-changed-services.py), CDC bootstrap script/imajını ve [CI/CD workflow'unu](../../../.github/workflows/ci-cd.yml) review edip `main`'e al.
2. `docker-compose.infra.yaml`, `docker/init-scripts/` ve `monitoring/alloy/` değişiklikleri infra kaynağını ve ardından CDC kaynağını deploy eder. PostgreSQL Compose veya init dosyası değiştiğinde workflow ayrıca dört outbox producer servisini deploy eder; servis başlangıçları Flyway migration'larını tamamladıktan sonra CDC çalışır. Alloy değişikliği uygulama servislerini deploy etmez. CDC yolları `docker-compose.cdc-bootstrap.yaml`, `debezium/`, `docker/Dockerfile.cdc-bootstrap` ve publication/connector script'leridir; bunlar CDC kaynağını deploy eder. Flyway migration'ları, uygulama kodu, test veya servis config değişiklikleri tek başına CDC deploy etmez. Bir migration CDC gereksinimini değiştiriyorsa ilgili CDC config/helper dosyası aynı değişiklikte güncellenir. İlk kurulum için `workflow_dispatch` ekranında `bootstrap_cdc=true` açıkça seçilir. `config-server/src/main/resources/configs/` değişikliği yedi uygulamayı yeniler; CDC veya infra yolu da değişmedikçe CDC kaynağı çalıştırılmaz. Ortak runtime Dockerfile'ı veya `scripts/dev.sh` değişikliği tüm uygulamaları etkiler.
3. Workflow `COOLIFY_DEPLOY_ENABLED` repository variable'ını kontrol eder. GitHub Actions repository variables içine `COOLIFY_URL=https://coolify.contraz.app` ve `COOLIFY_DEPLOY_ENABLED=false` eklendi. İlk kurulum kontrolleri bitene kadar `false` bırak; böylece push imajları yayımlasa da production deploy başlamaz.
4. Workflow `docker-compose.infra.yaml` değişikliklerinde Compose yapılandırmasını doğrulasın. `main` push'larında servis testleri ve GHCR push tamamlanmadan deploy başlatmasın. Deploy adımı infra/app hedeflerini ayırsın; webhook yanıtından deployment UUID alıp Coolify durumunu takip etsin. Bir deploy tamamlanmadan sıradaki servise geçmesin; başarısız deploy'da kalan sırayı durdursun. `main` push değişikliklerini son başarılı push workflow'undan itibaren hesapla; böylece bekleyen run iptal edilirse aradaki servis değişiklikleri sonraki run'a dahil olur. Güncel `main` commit'inden eski run'ları deploy etme.
5. İlk merge öncesi `.github/workflows/ci-cd.yml` içinde Actions izinlerini doğrula: `contents: read`, imaj yayınlayan job için `packages: write`. GitHub `production` Environment'ı mevcut. Sekiz Coolify deploy URL'si environment secret olarak eklendi; `COOLIFY_TOKEN` bekleniyor.
6. PR kontrolleri başarılı olduktan sonra Compose, değişiklik algılayıcı ve CI düzenlemesini `main`'e al. Push Actions'ının yedi `:main` imajını GHCR'a yayınladığını doğrula. Bu aşamada `COOLIFY_DEPLOY_ENABLED=false` kaldığı için production deploy çalışmamalı.

## 2. Coolify projesini ve Docker ağını sıfırdan oluştur

7. Coolify projesinin adını `contraz-app` kullan ve içinde `production` environment bulundur. Proje zaten varsa yenisini açma. Mevcut panelde eski Compose uygulaması `Exited`, eski `docker-registry` kaynağı da `Exited` durumda. Compose uygulamasına bağlı şu 10 volume mevcut:

   - `bw1chzlwl8b0cldymashvojo_postgres-user-data`
   - `bw1chzlwl8b0cldymashvojo_postgres-debate-data`
   - `bw1chzlwl8b0cldymashvojo_postgres-file-data`
   - `bw1chzlwl8b0cldymashvojo_mongo-data`
   - `bw1chzlwl8b0cldymashvojo_redis-data`
   - `bw1chzlwl8b0cldymashvojo_kafka-data`
   - `bw1chzlwl8b0cldymashvojo_prometheus-data`
   - `bw1chzlwl8b0cldymashvojo_grafana-data`
   - `bw1chzlwl8b0cldymashvojo_loki-data`
   - `bw1chzlwl8b0cldymashvojo_postgres-notification-data`

   Bunları silme veya yeni kurulumda mount etme. Yeni Compose kaynağı farklı container adları ve Coolify'ın oluşturduğu yeni, boş volume'larla çalışsın.
8. Sunucunun Coolify'da doğrulanmış ve deploy için kullanılabilir olduğunu, mimarisinin ARM64 olduğunu kontrol et. Mevcut Compose limitleri altyapıda yaklaşık 7.4 GiB, uygulamalarda 3.5 GiB bellek tanımlar; rolling sırasında hedef uygulamanın eski ve yeni container'ı kısa süre birlikte çalışır. İşletim sistemi payıyla birlikte yaklaşık 16 GiB RAM hedefle; disk kapasitesini DB/Kafka named volume'ları için ayrıca doğrula. Firewall'da public web trafiği için 80/443 açık, yönetim portları kısıtlı olsun.
9. Sunucunun `Destinations > New destination` bölümünde yeni destination oluştur:
   - Dashboard adı: `Contraz Production`
   - Docker network: `contraz-prod`
   - Server: uygulamaların çalışacağı production sunucusu
   Coolify bu ağı oluşturup proxy'yi ağa bağlar. Tüm infra Compose ve Docker Image kaynaklarında aynı destination'ı seç.
10. `api.contraz.app` DNS kaydının bu sunucuya gittiğini doğrula. Başka bir public servis domain'i gerekiyorsa aynı aşamada DNS'ini hazırla; iç servisler için domain açma.
11. Coolify `Sources` içindeki `contraz-coolify-prod` GitHub App kaynağını kullan. GitHub kurulumunda `Only select repositories` seçili ve yalnız `IUmutAydin/Contraz-API` işaretli olsun; Preview Deployments kapalı kalsın. Coolify'da repository picker içinde `Contraz-API` görünmesini doğrula. Kaynak kuruldu ve depo listeleniyor.

## 3. Production altyapı Compose kaynağını hazırla

12. `docker-compose.infra.yaml` içinde yalnız şu servisler olsun: `postgres-user`, `postgres-debate`, `postgres-shared`, `mongodb`, `app-redis`, `kafka`, `kafka-connect`, `kafka-ui`, `alloy`. Config Server, Eureka, gateway, diğer Spring servisleri ve connector bootstrap burada bulunmasın.
13. Bu servislerin image'larını, healthcheck'lerini, environment anahtarlarını, `restart: unless-stopped` ayarını, volume mount hedeflerini, DB init script/config tanımlarını ve mevcut kaynak limitlerini [`docker-compose.yaml`](../../../docker-compose.yaml) içinden taşı. Gerçek secret değerlerini Git'e yazma; Compose değişkenleri `${...}` olarak kalsın.
14. İlk kurulum için named volume'ları yeni ve boş bırak. PostgreSQL init script'leri yalnız ilk boş volume başlatılırken çalışır; bu nedenle `docker/init-scripts/postgres-user/`, `postgres-debate/` ve `postgres-shared/` içeriklerini ve mount hedeflerini koru. `file_db` ve `notification_db` aynı `postgres-shared` instance'ında, ayrı DB/rol olarak oluşturulsun.
15. Önceki durdurulmuş Compose kaynaklarıyla container adı çakışmaması için altyapı PostgreSQL container adları `contraz-user-pg`, `contraz-debate-pg`, `contraz-postgres-shared` olmalı. PostgreSQL, MongoDB ve Redis için host portu publish etme; servisler Coolify'ın özel destination ağı üzerinden erişir.
16. Coolify `+ New > Private Git Repository > Docker Compose` ile `Contraz Infrastructure` adlı Git tabanlı infra kaynağı oluştur:
   - Project/Environment: `production`
   - Repository: `Contraz-API`
   - Branch: `main`
   - Base Directory: `/`
   - Docker Compose Location: `docker-compose.infra.yaml`
   - Server ve destination: `Contraz Production`
   - Git auto-deploy: kapalı; deploy'u Actions webhook'u başlatacak
17. Infra kaynağında `Advanced > Docker Compose > Predefined Network > Connect to predefined network` ayarını aç. Böylece Compose içindeki servisler kendi stack ağlarına ek olarak `contraz-prod` ağına bağlanır. Compose servis adlarının shared ağda aşağıdaki alias'ları verdiğini kontrol et; Coolify adları önekleyebildiğinden gerçek isimleri doğrula: `postgres-user`, `postgres-debate`, `postgres-shared`, `mongodb`, `app-redis`, `kafka`, `kafka-connect`, `alloy`.
18. Infra Compose `Environment Variables` alanına `.env.example` ve Compose servis bloklarında bulunan gerekli anahtarları gir: PostgreSQL admin/DB/rol parolaları ve DB adları, `DEBEZIUM_DB_PASSWORD`, `MONGO_USER`, `MONGO_PASSWORD`, `REDIS_PASSWORD`, `KAFKA_UI_PASSWORD` ve Alloy için `GRAFANA_CLOUD_PROMETHEUS_*`, `GRAFANA_CLOUD_LOKI_*`, `GRAFANA_CLOUD_OTLP_*`. PostgreSQL/MongoDB/Redis host portu, `CONNECTORS_DIR` veya `KAFKA_CONNECT_URL` tanımlama. Production değerlerini güvenli secret manager'dan üret/kopyala; örnek veya geliştirme parolalarını kullanma.
19. Coolify'da yeni Git tabanlı Compose tanımını deploy et. PostgreSQL/MongoDB/Redis/Kafka/Kafka Connect/Alloy health durumlarını, yeni boş volume mount'larını, `contraz-prod` ağı üyeliklerini ve alias'ları doğrula. İlk PostgreSQL loglarında üç init script'in çalıştığını; `file_db` ve `notification_db`'nin oluştuğunu kontrol et. Public trafik açılmadan önce dört PostgreSQL DB'si, MongoDB ve S3-compatible medya bucket'ı için sunucudan bağımsız yedek hedefi ve takvimi oluştur; en az bir yedeği geri yükleyerek doğrula. Redis'i kaynak veri kabul etme; yeniden başlatma sonrası cache/presence/reaction akışının beklenen şekilde toparlandığını doğrula.
20. Infra kaynağı deploy edildikten sonra Kafka Connect'in sağlıklı olduğunu doğrula. Bu aşamada connector init çalışmaz; outbox tabloları oluşturulana kadar bekleme ve connector kayıt işlemleri ayrı CDC Compose kaynağında yürütülür.

## 4. GHCR ve yedi Docker Image uygulamasını oluştur

21. GHCR paketleri private ise Coolify `Registries > Log in > GHCR` bölümünde username ve yalnız `read:packages` yetkili token tanımla. Coolify'ın production sunucusunda uygulama ve `contraz-app-cdc-bootstrap:main` imajlarını çekebildiğini doğrula. GitHub Actions `GITHUB_TOKEN` paket yazma iznine sahip olmalı; GHCR package access ayarlarında workflow repository'sine erişim ver.

    Aynı `production` projesinde `+ New > Private Git Repository > Docker Compose` ile `Contraz CDC Bootstrap` adlı ayrı Git tabanlı Compose kaynağı oluştur. Repository `Contraz-API`, branch `main`, base directory `/`, Compose location `docker-compose.cdc-bootstrap.yaml`, destination `Contraz Production` olsun. Infra kaynağıyla aynı `Connect to predefined network` seçimini ve `contraz-prod` ağını kullan. Coolify Compose kaynaklarına kendi ağını verdiği için bu ortak ağ bağlantısı gereklidir; DNS adları öneklenebileceğinden gerçek servis alias'larını doğrula. `publication-init` PostgreSQL alias'larını, `connector-init` Kafka Connect alias'ını DNS üzerinden deploy başında kontrol eder ve çözümleme hatasında açık ağ/alias mesajıyla hemen başarısız olur. Host portu ve public domain ekleme. Resource environment'ına `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_USER_DB`, `POSTGRES_USER_DB_USER`, `POSTGRES_DEBATE_DB`, `POSTGRES_DEBATE_DB_USER`, `POSTGRES_FILE_DB`, `POSTGRES_FILE_DB_USER`, `POSTGRES_NOTIFICATION_DB`, `POSTGRES_NOTIFICATION_DB_USER` değerlerini gir. Admin kullanıcısı/parolası üç PostgreSQL instance'ında da aynıdır; DB adı ve owner rollerini infra kaynağı ile eşleştir. `DEBEZIUM_DB_PASSWORD` bu kaynağa verilmez; secret yalnız Kafka Connect worker'ında kalır.
22. Coolify `production` projesinde her satır için `+ New > Docker Image` seçip tablo adlarıyla yedi ayrı kaynak oluştur. `Image Name` alanı `ghcr.io/iumutaydin/<imaj son eki>`, `Tag` alanı `main`, digest alanı boş olsun. `General` ayarlarında tabloya göre `Ports Exposes`, RAM limiti ve `Network Aliases` alanını doldur.
23. Her uygulamada destination `Contraz Production` (`contraz-prod`) olsun. `Port Mappings` boş kalsın; `container_name`, Consistent Name, Custom Container Name ve sabit IP kullanma. Bunlar iki container'ın aynı anda çalışmasını engelleyebilir. Internal servisler için public domain tanımlama.
24. Yalnız `api-gateway` için `https://api.contraz.app` public rotasını iç `8080` portuna yönlendir. Coolify'ın `Domains` alanını boş bırak; aynı host için otomatik router üretme. Mevcut güvenlik kuralını korumak için `General > Container Labels` altında manuel Traefik labels kullan:

    ```text
    traefik.enable=true
    traefik.docker.network=contraz-prod
    traefik.http.routers.api.rule=Host(`api.contraz.app`) && !PathPrefix(`/actuator`)
    traefik.http.routers.api.entrypoints=websecure
    traefik.http.routers.api.tls=true
    traefik.http.services.api.loadbalancer.server.port=8080
    ```

    DNS kaydı gateway'e gitmeli. Gateway henüz Deploy edilmediyse bu label'lar trafik açmaz; public doğrulamayı CDC adımı bitene kadar yapma.
25. Tablodaki HTTP health check'lerini her uygulamanın Coolify `Healthcheck` bölümünde tanımla: Method `GET`, Scheme `http`, Host `localhost`, doğru iç port/path, interval `10s`, timeout `10s`, retries `30`, start period `240s`. `config-server` için `/actuator/health`; diğerleri için tabloda verilen readiness path'ini kullan. Coolify HTTP check'i container içinden `curl` ile çalışır. Bu readiness yolları harici DB/Redis/Mongo/S3 sağlığını tek başına doğrulamaz.
26. [`docker/Dockerfile.runtime`](../../../docker/Dockerfile.runtime) içindeki `curl` kurulumunu koru; Coolify HTTP health check'leri bu programı container içinde çalıştırır. Bu Dockerfile değişikliği ortak runtime imajını kullanan yedi servisin imajlarını yeniden yayınlamalıdır.
27. `Advanced > Operations > Stop Grace Period` değerini tüm Docker Image kaynaklarında `60s` yap. Restart politikasını `unless-stopped` olarak doğrula.
28. Her Docker Image kaynağının `Environment Variables` alanına tabloda gösterilen uygulama değişkenlerini **Runtime only** olarak ekle. Değerleri repo `.env` dosyasından değil, güvenli production secret store'dan al. Compose'taki `${VAR:-default}` fallback değerlerini de hesaplanmış efektif değer olarak gir; Docker Image kaynağı bu Compose fallback'lerini devralmaz. `STORAGE_AUTO_CREATE=false` kullanılıyorsa file-service'i deploy etmeden önce S3 bucket'ının var olduğunu doğrula.

| Kaynak | Runtime değişkenleri |
|---|---|
| `config-server` | `SPRING_PROFILES_ACTIVE=native`; `POSTGRES_USER`, `POSTGRES_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION`, `JWT_REFRESH_EXPIRATION`, `GATEWAY_SECRET`, `REDIS_PASSWORD`, `MONGO_USER`, `MONGO_PASSWORD`, `POSTGRES_USER_DB_PASSWORD`, `POSTGRES_DEBATE_DB_PASSWORD`, `POSTGRES_FILE_DB_PASSWORD`, `POSTGRES_NOTIFICATION_DB_USER`, `POSTGRES_NOTIFICATION_DB_PASSWORD`, `DEBEZIUM_DB_PASSWORD` |
| `eureka-server` | `SPRING_PROFILES_ACTIVE=prod`, `CONFIG_SERVER_URL=http://config-server:8888` |
| `api-gateway` | `SPRING_PROFILES_ACTIVE=prod`, `CONFIG_SERVER_URL=http://config-server:8888`, `JWT_SECRET`, `JWT_EXPIRATION`, `GATEWAY_SECRET`, `REDIS_PASSWORD`, `SWAGGER_ENABLED`, `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT=http://alloy:4318/v1/traces`, `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_TRANSPORT=http` |
| `user-service` | `SPRING_PROFILES_ACTIVE=prod`, `CONFIG_SERVER_URL=http://config-server:8888`, `POSTGRES_USER_DB_USER`, `POSTGRES_USER_DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION`, `JWT_REFRESH_EXPIRATION`, `GATEWAY_SECRET`, `RESEND_API_KEY`, `RESEND_API_URL`, `MAIL_FROM`, ortak OTLP endpoint/transport |
| `debate-service` | `SPRING_PROFILES_ACTIVE=prod`, `CONFIG_SERVER_URL=http://config-server:8888`, `POSTGRES_DEBATE_DB_USER`, `POSTGRES_DEBATE_DB_PASSWORD`, `MONGO_USER`, `MONGO_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION`, `JWT_REFRESH_EXPIRATION`, `GATEWAY_SECRET`, `REDIS_PASSWORD`, `LIVEKIT_URL`, `LIVEKIT_API_URL`, `LIVEKIT_API_KEY`, `LIVEKIT_API_SECRET`, `LIVEKIT_TOKEN_TTL_HOURS`, ortak OTLP endpoint/transport |
| `file-service` | `SPRING_PROFILES_ACTIVE=prod`, `CONFIG_SERVER_URL=http://config-server:8888`, `POSTGRES_FILE_DB_USER`, `POSTGRES_FILE_DB_PASSWORD`, `GATEWAY_SECRET`, `STORAGE_ENDPOINT`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY`, `STORAGE_PROFILES_BUCKET`, `STORAGE_REGION`, `STORAGE_PATH_STYLE`, `STORAGE_AUTO_CREATE`, `STORAGE_PROFILES_PUBLIC_URL`, ortak OTLP endpoint/transport |
| `notification-service` | `SPRING_PROFILES_ACTIVE=prod`, `CONFIG_SERVER_URL=http://config-server:8888`, `POSTGRES_NOTIFICATION_DB_USER`, `POSTGRES_NOTIFICATION_DB_PASSWORD`, `GATEWAY_SECRET`, `SWAGGER_ENABLED`, ortak OTLP endpoint/transport |

## 5. GitHub Actions ve Coolify webhook'larını bağla

29. Coolify `Settings > Advanced > API Access` zaten açık. `Keys & Tokens > API Tokens` içinde tek token oluştur ve `deploy` ile `read` yetkilerini birlikte seç. Token sahibi ilgili takımda owner/admin kalmalı. Token'ın `Bearer ` öneki olmadan tam değerini GitHub `COOLIFY_TOKEN` environment secret'ına kaydet. Root yetkisi verme.
30. `Contraz Infrastructure Production`, `Contraz CDC Bootstrap` ve yedi uygulamanın `Webhooks > Deploy Webhook (auth required)` URL'lerini `production` GitHub Environment secrets alanına ekle. Secret adları: `COOLIFY_WEBHOOK_INFRA`, `COOLIFY_WEBHOOK_CDC_BOOTSTRAP`, `COOLIFY_WEBHOOK_CONFIG_SERVER`, `COOLIFY_WEBHOOK_EUREKA_SERVER`, `COOLIFY_WEBHOOK_API_GATEWAY`, `COOLIFY_WEBHOOK_USER_SERVICE`, `COOLIFY_WEBHOOK_DEBATE_SERVICE`, `COOLIFY_WEBHOOK_FILE_SERVICE`, `COOLIFY_WEBHOOK_NOTIFICATION_SERVICE`. Altyapı için eski `Contraz Infrastructure` kaynağını kullanma.
31. `COOLIFY_URL`, `COOLIFY_CDC_BOOTSTRAP_RESOURCE_UUID` ve `COOLIFY_DEPLOY_ENABLED=false` repository variable olarak kaydet. UUID, `Contraz CDC Bootstrap` kaynak URL'sindeki UUID'dir; workflow bu kaynakta `running:healthy` durumunu Coolify API üzerinden bekler. `COOLIFY_TOKEN` değerini `Settings > Environments > production > Environment secrets` içine ekle. `COOLIFY_ORIGIN_IP` yalnız GitHub Actions'ın Coolify URL'sini çözümlemesinde sorun çıkarsa gerekir. URL ve token'ları workflow loglarına yazdırma.
32. Workflow routing'ini şu sıraya göre uygula:
   - `infra_changed=true`: önce `COOLIFY_WEBHOOK_INFRA` çağır ve deployment'ın tamamlanmasını bekle.
   - `docker-compose.infra.yaml` veya `docker/init-scripts/` değiştiyse dört outbox producer servisini sırayla deploy et; bunların Flyway migration'ları tamamlanmadan CDC bootstrap'a geçme. Ardından dosya değişikliklerinin seçtiği diğer uygulamaları deploy et.
   - Yalnız CDC veya infra yolları değiştiğinde `COOLIFY_WEBHOOK_CDC_BOOTSTRAP` çağır; workflow Coolify API'den kaynağın `running:healthy` olmasını bekler. Uygulama kodu ve Flyway migration deploy'larında CDC kaynağına webhook gönderilmez.
   - CDC bootstrap bu deployment için tetiklendiyse başarılı olmadan `api-gateway` deploy etme. Config Server ortak YAML değişikliği tüm uygulamaları yeniler; tek başına CDC bootstrap tetiklemez.
   - Her webhook yanıtındaki deployment UUID'sini `COOLIFY_TOKEN` ile Coolify API `GET /api/v1/deployments/{uuid}` üzerinden izle; deployment başarısızsa sıradaki kaynağı deploy etme.
33. GitHub Environment secret'ları, CDC Compose kaynağı ve değişkenler hazır değilken `COOLIFY_DEPLOY_ENABLED=false` bırak. İlk kurulumda infra kaynağını doğruladıktan sonra `COOLIFY_DEPLOY_ENABLED=true` yap ve Actions `workflow_dispatch` ekranında `bootstrap_cdc=true` seçerek tek seferlik bootstrap akışını başlat. Sonraki `main` push'ları otomatik deploy edilir.

## 6. İlk açılış sırası ve Debezium hazırlığı

34. `Contraz Infrastructure Production` Compose kaynağını deploy et ve PostgreSQL/MongoDB/Redis/Kafka/Kafka Connect/Alloy health durumlarını, yeni volume'ları, `contraz-prod` ağını ve alias'ları doğrula. Dört PostgreSQL DB'si, MongoDB ve S3-compatible medya bucket'ı için sunucudan bağımsız yedek hedefi/takvimi kur ve en az bir yedeği geri yükleyerek doğrula. Gateway henüz deploy edilmediğinden public trafik kapalı kalır.
35. `workflow_dispatch` ekranında `bootstrap_cdc=true` seç. Workflow, config-server ve Eureka'yı; ardından file-service (pilot), user-service, debate-service ve notification-service'i deploy eder. Uygulama startup'ı Flyway migration'larını tamamlayıp `outbox_events` tablolarını oluşturur.
36. Actions producer servislerinin Flyway migration'ları bittikten sonra `Contraz CDC Bootstrap` Compose kaynağını deploy eder. `publication-init` önce başarı işaretini siler, PostgreSQL DNS alias'larını doğrular, dört DB'de outbox tablolarını bekler ve izin/publication'ları idempotent hazırlar. Yalnız bu adım başarıyla tamamlanırsa `connector-init` connector'ları kaydeder/günceller, FAILED connector/task'ları bir kez yeniden başlatır ve her dört connector ile task'ın `RUNNING` olmasını bekler. `cdc-ready` healthcheck'i hem ilk başarı işaretini hem de sonraki her kontrol aralığında tüm connector/task durumlarının `RUNNING` olduğunu doğrular. Böylece başarısız init'ten kalan eski işaret veya daha sonra bozulan connector durumu sağlıklı görünmez.
37. GitHub Actions, Coolify deployment'ı bittikten sonra `COOLIFY_CDC_BOOTSTRAP_RESOURCE_UUID` kaynağının `running:healthy` durumuna gelmesini bekler. Başarısızlık veya timeout halinde workflow durur ve gateway webhook'unu çağırmaz. Bu akışta sunucuya SSH yapılmaz ve `prepare-outbox-publications.sh` elle çalıştırılmaz. Coolify deployment ve `cdc-ready` loglarını troubleshooting için kullan.
38. CDC gate geçince workflow `api-gateway` kaynağını deploy eder. `https://api.contraz.app` için TLS, login, ana API endpoint'leri, dosya URL akışı, WebSocket/STOMP bağlantısı ve reconnect davranışını smoke test et. Eureka registry'de `USER-SERVICE`, `DEBATE-SERVICE`, `FILE-SERVICE` ve `NOTIFICATION-SERVICE` kayıtlarının `UP` olduğunu doğrula.
39. Uygulama logları, 5xx oranı, restart sayısı, DB bağlantıları ve Kafka consumer lag'i gözle. Bu ilk kurulumda yeni ve boş DB'ler kullanıldığını; önceki üretim verisinin taşınmadığını tekrar teyit et.

## 7. Sonraki deploy ve geri dönüş

40. Günlük uygulama kodu veya Flyway migration değişikliğinde Actions hedef servisi test/build/push edip deploy eder; CDC kaynağı yeniden deploy edilmez. CDC ya da infra dosyası değiştiğinde ilgili kaynaklar deploy edilir ve CDC health gate'i çalışır. PostgreSQL Compose veya init değişikliği olduğunda dört producer servisi de deploy edilerek yeni/boş DB'lerde Flyway tablolarının oluşturulması sağlanır. Coolify loglarında `Rolling update started`, `New container is healthy`, `Rolling update completed` sırasını ve deploy sırasında gerçek API isteklerinin başarılı olduğunu doğrula.
41. Deploy öncesi eski/yeni sürümlerin birlikte çalışmasını bozacak DB migration, event sözleşmesi, Kafka consumer veya scheduled task değişikliğini expand/contract ve idempotency adımlarıyla geriye uyumlu hale getir.
42. Başarısız uygulama deploy'unda ilgili Coolify Docker Image kaynağının önceki başarılı deployment'ına rollback et veya `Tag` alanını saklanan commit SHA imajına alıp redeploy et. DB volume'larını değiştirme.
43. `docker-compose.infra.yaml` deploy'u altyapı yığınını etkileyebilir; Compose kaynaklarında rolling garanti edilmez. Infra dosyası, DB init script'i, Debezium veya Alloy değişikliklerini ayrı bakım penceresinde deploy et. PostgreSQL/Kafka container'larında da tek tek rolling istenirse bunları ayrıca bağımsız Coolify kaynaklarına taşımak gerekir.

## Coolify resmi rehberleri

- [Docker Image uygulaması](https://coolify.io/docs/applications/deployments/docker-image)
- [Rolling updates ve engel koşulları](https://coolify.io/docs/applications/deployments/rolling-updates)
- [Health check](https://coolify.io/docs/applications/configuration/health-checks)
- [Ağlar ve destination](https://coolify.io/docs/core/networking-in-coolify)
- [GitHub Actions deploy akışı](https://coolify.io/docs/applications/sources/github/actions)
- [GHCR registry girişi](https://coolify.io/docs/applications/builds/docker-registries)
- [Deploy webhook ve token](https://coolify.io/docs/core/automation/deploy-webhooks)
- [Coolify API deployment durumunu okuma](https://coolify.io/docs/api/endpoints/deployments/get-deployment-by-uuid)
- [Coolify API token yetkileri](https://coolify.io/docs/api/permissions)
- [Dockerfile build ayarı](https://coolify.io/docs/applications/builds/dockerfile)
