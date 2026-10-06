# Coolify ve CI/CD işletim planı

## Hedef

Coolify uygulama ve container yönetimi için kullanılmaya devam eder. GitHub Actions servisleri test eder, Java paketlerini üretir ve ARM64 runtime imajlarını GHCR'a yollar. Self-hosted metrik, log ve trace depoları kaldırılır; Grafana Cloud'a yalnızca hafif Alloy collector üzerinden veri gönderilir.

Bu branch yalnız repo değişikliklerini içerir. Üretim Compose'u başlatılmadı, canlı PostgreSQL verisi taşınmadı ve Coolify API'si çağrılmadı.

## Uygulanan repository değişiklikleri

### CI/CD ve imajlar

- `.github/workflows/ci-cd.yml` PR'da yalnız değişen Java servislerinin unit ve `*IT` testlerini `scripts/dev.sh package-verify` ile tek Maven çalıştırmasında çalıştırır. `main` push'unda aynı komut test edip JAR'ı tek Maven çalıştırmasında paketler; GitHub-hosted runner üzerinde üretilen runtime-only imaj Buildx ile `linux/arm64` hedeflenerek GHCR'a hem commit SHA hem `main` etiketiyle gönderilir. Production sunucu GitHub Actions runner'ı olarak kullanılmaz.
- Coolify sunucusu Maven build yapmaz; Compose GHCR imajlarını kullanır. Local Compose override mevcut servis Dockerfile'larını ve BuildKit Maven cache'ini kullanmaya devam eder.
- Değişiklik algılama Java servis kodu için gereken image matrisini seçer. Config Server config YAML'ları config-server JAR'ına `classpath:/configs` olarak paketlenir; bu dosyalardan biri değişince çalışan servislerin yeni ayarı başlangıçta alabilmesi için tüm servisler test edilip yeniden imajlandırılır. Deploy gerektiren `main` push'unda testler ve gerekli imaj build/push işleri başarılı olunca Coolify webhook'u otomatik çağrılır. Herhangi bir zorunlu iş başarısız olursa deploy çalışmaz. Deployment `production` GitHub Environment üzerinden yürür.
- Compose uygulama imajlarında doğrudan `main` tag'ini kullanır; servis başına image-tag environment değişkeni yoktur. GitHub Actions değişen servisleri commit SHA ve `main` etiketleriyle GHCR'a yollar. SHA tag'i build izlenebilirliği içindir, Compose'tan doğrudan seçilemez. Standart rollback, ilgili commit'i `main` üzerinde revert edip Actions'ın yeni `:main` imajını üretmesi ve başarılı pipeline sonunda Coolify'a deploy etmesidir. Belirli bir SHA imajını doğrudan deploy etmek için Compose image referansını repoda o SHA'ya çevirmek gerekir. Coolify Git auto-deploy kapalı tutulur; deploy'u başarılı GitHub Actions pipeline'ı webhook üzerinden başlatır. GHCR imajı private ise Coolify sunucusunda `read:packages` yetkili pull credential tanımlanmalı.

### Docker Compose, config ve sağlık kontrolleri

- PostgreSQL init script'leri ve Alloy config'i inline Compose config'lerinden dizin bind mount'larına taşındı. Config Server YAML'ları Config Server JAR'ına paketlenir; runtime host mount'u kullanılmaz.
- `debezium-connector-init`, önceki uygulamadaki `curlimages/curl:8.12.1` Compose servisi olarak geri eklendi. Connector JSON'ları ve `scripts/deploy-connectors.sh` repo dizinlerinden bind mount edilir; bunun için sunucuda ayrıca dosya kopyalama adımı yoktur. Connector init için CI/CD workflow'una yeni build adımı eklenmedi.
- Java servisleri için graceful stop süreleri, liveness healthcheck'leri ve Eureka/Kafka/DB bağımlılıklarında `service_healthy` başlangıç sırası ayarlandı. Redis healthcheck komutu düzeltildi.
- Mongo healthcheck'i shell olmadan `mongosh` ile `ping` komutu çalıştıracak şekilde düzeltildi. Kafka broker healthcheck'i `kafka-broker-api-versions` komutunu doğrudan çalıştırır. Kafka UI healthcheck'i önceki kapsam kararı gereği değişmedi; Alloy healthcheck'inde `CMD-SHELL` yanıtın `isReady=true` alanını denetlemek için kullanılıyor.
- `restart: unless-stopped` korundu. Compose `depends_on` yalnız başlangıç sırasını ve hazır olmayı yönetir; sonradan bozulan bağımlılıkta uygulamayı yeniden başlatmaz. Coolify sağlık alarmı ayrıca kurulmalı.
- Kafka UI Compose bloğunda değişiklik yapılmadı; `latest` tag'i bu servis için sabitlenmemiştir. Bu, uygulama imajlarının `main` tag standardından ayrı bir istisnadır ve aynı config'ten tekrarlanabilir image sürümü sağlamaz. Kafka UI'ı değiştirmeme kararı nedeniyle tag pinleme ayrı bir karar olarak kalır.

### Kaynak tüketimi

- Kafka 2 GiB, Kafka Connect 768 MiB container memory limitlerinde kalır; `kafka_data` volume adı korunur. Compose'ta Kafka için `KAFKA_HEAP_OPTS`, Connect için `HEAP_OPTS` pin'lenmez.
- Java uygulama servislerinde Compose `JAVA_TOOL_OPTIONS` ve sabit heap override'ı yoktur. JVM heap'i image/JDK varsayılanlarıyla container limitine göre belirlenir; JVM'nin gerçekten kullandığı seçenekler ilk deploy'dan sonra incelenir.
- Runtime girişindeki `-XX:+ExitOnOutOfMemoryError` Compose JVM argümanı değildir ve Dockerfile runtime davranışı olarak kalır. Spring scheduler, executor, Hikari ve Kafka listener ayarları Config Server YAML'ında kalır.
- Mevcut container hard limitleri başlangıç için korunuyor: PostgreSQL user 768 MiB, debate 1 GiB, shared 768 MiB; MongoDB 1 GiB; Redis 512 MiB; Kafka 2 GiB; Connect 768 MiB; config/eureka 256 MiB; gateway/user/file/notification 512 MiB; Kafka UI 384 MiB; isteğe bağlı Alloy 192 MiB.
- Compose hard cap toplamı Kafka UI dahil yaklaşık 10.6 GiB, Alloy profiliyle 10.8 GiB; reservations toplamı sırasıyla yaklaşık 4.7 ve 4.8 GiB'dir. Sunucunun nominal 16 GiB belleğine göre Alloy açıkken teorik olarak yaklaşık 5.2 GiB host payı kalır. Bunlar gerçek kullanım veya fiziksel olarak rezerve RAM değildir. Limitler servislerin `memory.current`, `memory.peak`, JVM heap/GC, health ve gerçek trafik penceresiyle gözden geçirilecek; Coolify'da farklı ikinci limit tanımlanmayacak ve uygulanan cgroup limiti deploy sonrası doğrulanacak.
- 10 vCPU için Compose'ta CPU quota tanımlı değil; JVM'ler host CPU sayısını görür. Bellek ayarına ek olarak `ActiveProcessorCount` veya CPU limitleri tahminle konmadı; CPU kullanımı ve gecikme ölçümleriyle ayrıca belirlenmeli.
- Ortak config'te virtual thread'ler kapatıldı. Scheduler havuzları user 2, debate 1, file 2, notification 1 thread oldu; WebSocket heartbeat havuzu servis başına config'ten 1 thread olarak ayarlanıyor. Ortak task executor 2 core, 4 max thread ve 100 kuyruk kapasitesiyle sınırlandı.
- Debate ve notification servislerindeki 3 concurrency kullanan Kafka listener'ları 1'e çekildi. Consumer group başına paralellik azalacağı için consumer lag ve event latency takip edilmeli.

### PostgreSQL ve Debezium

- User ve debate PostgreSQL instance'ları ayrı kalır.
- File ve notification servislerinin ayrı `file_db` / `notification_db` veritabanları tek `postgres-shared` instance'ında tutulur. Aynı PostgreSQL rolü ve WAL kaynağı paylaşılır; veritabanı, uygulama rolü, Flyway geçmişi, outbox ve publication'lar ayrıdır.
- `postgres-shared` memory limiti 768 MiB, PostgreSQL logical slot başına WAL koruma tavanı 2 GiB, `max_wal_senders=4`, `max_replication_slots=4` olarak ayarlandı.
- File ve notification Hikari `minimum-idle` 3'ten 1'e düşürüldü; her servisin en yüksek 10 bağlantı kapasitesi korunarak başlangıçtaki boş PG backend sayısı azaltıldı.
- İlk kurulumda `postgres_shared_data` boş named volume olur; Compose proje kapsamlı fiziksel volume'u oluşturur ve PostgreSQL image'ı `docker/init-scripts/postgres-shared/01-create-users.sh` dosyasını çalıştırarak `file_db` ile `notification_db` veritabanlarını ve rollerini hazırlar. Bu plan sıfırdan kurulum içindir; eski volume kopyalama veya notification database taşıma adımı yoktur. PostgreSQL init script'leri var olan volume'da tekrar çalışmayacağından, kurulumdan önce volume'un gerçekten yeni/boş olduğunu doğrula.
- Notification CDC ilk kurulumda `notification-outbox-connector`, `debezium_notification` slotu ve `dbz_notification_outbox_pub` publication'ı ile kaydedilir. Connector kaydı ve topic routing mevcut event topic sözleşmesini kullanır; önceden var olan connector, slot veya offset'i taşıma adımı yoktur.
- `scripts/prepare-outbox-publications.sh` Flyway migration'larından sonra outbox publication ve Debezium select izinlerini doğrular/oluşturur.
- Eski notification PostgreSQL volume'u Compose tanımından çıkarıldı ancak silinmez. `docker compose down -v` kullanılmamalı; volume geri dönüş penceresi tamamlanana dek sunucuda saklanmalı.

### Grafana Cloud

- Prometheus, Grafana, Loki ve Promtail servisleri/konfigürasyonları kaldırıldı. Yerine normal Compose deploy'unda çalışan Alloy eklendi. Kafka UI aynen kaldı.
- Alloy 5 uygulamanın `/actuator/prometheus` endpoint'lerinden HTTP, Hikari, JVM ve Micrometer metriklerini 30 saniyede bir Grafana Cloud'a yollar; tüm Docker container loglarını Loki'ye yollar ve OTLP trace alıcısını açar.
- Beş uygulama POM'una Spring Boot OpenTelemetry starter eklendi. Trace örnekleme oranı `%5`; JSON loglarında `traceId` ve `spanId` bulunur ve Loki'de yüksek kardinaliteli label değil structured metadata olur.
- Cloud kimlik bilgileri `.env.example`'da yalnız değiştirilebilir örnek değer olarak gösterilir. Gerçek token'lar Coolify environment/secrets alanında tutulmalıdır.
- Docker socket üzerindeki `:ro` mount, Docker API işlemlerini read-only yapmaz. Mevcut Alloy discovery/log toplama yapılandırması daemon socket'ine erişir; Alloy ele geçirilirse Docker API üzerinden host container'ları üzerinde etkili işlemler yapılabilir. İlk yayında bu risk bilinçli olarak kabul edilir ve mevcut mount korunur; erişim kısıtlı kabul edilmemelidir. Ayrı güvenlik iyileştirmesi olarak Docker API'sini gerekli endpoint'lerle sınırlayan socket proxy veya host `json-file` loglarını salt-okunur mount'tan toplama değerlendirilecektir.

## Mevcut sunucu ölçümünden çıkanlar

- Sunucu donanım bilgisi 16.384 MiB nominal RAM, 10 vCPU, ARM64 ve 512 GiB HDD gösteriyor. Daha önce paylaşılan Linux ölçümünde yaklaşık 15 GiB OS-visible RAM ve 7.8 GiB available vardı; bu anlık bir snapshot'tır, güncel host kullanımını göstermez.
- Kafka container limiti 1 GiB ve JVM heap'i `-Xms1G -Xmx1G` idi. Cgroup peak yaklaşık 956 MiB, cgroup OOM sayaçları sıfır, broker 18 topic / 123 partition ve Java 105 thread gösteriyordu. Restart sayısı 771 olarak ölçüldü.
- O ölçümde Compose repo'sunda heap değeri yokken çalışan deployment'da `-Xms1G -Xmx1G` bulunması Coolify env/image startup defaults ile repo arasında fark olabileceğini gösterdi. Compose'taki tahmini JVM override'ları kaldırıldı; yeni kurulum sonrası etkin JVM flag'leri ve cgroup limitleri ayrıca doğrulanmalı.
- Kafka 2 GiB container memory limiti korunur; bu dosya artık belirli bir Xmx hedefi varsaymaz. Önce 24 saat, sonra 7 gün cgroup peak/events, etkin heap/GC, restart sayısı, broker health, Connect health ve consumer lag izlenmeli.

## Canlıya almadan önce gerekli operatör işleri

1. [Grafana Cloud gözlemlenebilirlik rehberindeki](../../docs/operations/observability/OBSERVABILITY.md) portal adımlarını izleyerek stack'e özel `metrics:write`, `logs:write` ve `traces:write` izinlerini içeren tek token ile her sinyalin endpoint/instance ID'sini oluştur. Coolify Compose environment/secrets alanına rehberdeki değişkenleri ekle. İlk yayında Alloy mevcut Docker socket mount'u ile başlar; bu bilinçli risk kabulüdür, `:ro` Docker API erişimini read-only yapmaz. Beş Spring servisi trace endpoint'ini Compose'taki Spring Boot `management.opentelemetry.tracing.export.otlp` ayarlarından alır. İlk deploy'da metrics, logs ve traces alımını Explore'da doğrula. Host/container RAM, Kafka lag/restart ve PG WAL metrikleri şu an toplanmıyor; bunlar için ayrıca Alloy exporter veya başka bir metrics kaynağı gerekir.
2. Coolify repo deploy branch'ini main olarak ayarla, GHCR pull credential tanımla, Git auto-deploy kapat ve deploy-only token ile authenticated webhook URL oluştur. GitHub secrets `COOLIFY_WEBHOOK`, `COOLIFY_TOKEN` ve `production` environment protection gerekir. Deploy gerektiren `main` push'unda CI başarılı olduğunda Actions webhook'u otomatik çağırır.
3. Sunucudaki yeni Compose volume'larının boş olduğunu doğrula ve ilk Coolify deploy'unu yap. PostgreSQL init script'i `file_db` ile `notification_db`'yi oluşturur; uygulama servislerinin Flyway migration'ları outbox tablolarını hazırlar. API gateway'in Traefik rotası deploy ile açılır. Connector'lar başlamadan üretilen event'lerin kaçırılabileceği kısa CDC penceresi ilk kurulum için kabul edilmiştir. Eski PostgreSQL datalarını bu volume'lara kopyalama.
4. Uygulama migration'ları tamamlanınca tek seferlik olarak `bash scripts/prepare-outbox-publications.sh` çalıştır. Bu adım PostgreSQL publication ve Debezium SELECT izinlerini oluşturur. Coolify Compose deploy'unda `debezium-connector-init` connector'ları kaydeder. Kafka Connect REST yalnız Compose ağı içinde erişilir.
5. Notification API/Flyway, file-service, Debezium slot/publication, Kafka event akışı ve cloud metrik/log/trace alımını doğrula. Boş volume init script'leri yalnızca ilk `initdb` sırasında çalışır; sonraki normal deploy'larda veritabanı volume'ları korunur.

## GitHub Actions ayarları

| Tür | Ad | Kullanım |
|-----|----|----------|
| Secret | `COOLIFY_WEBHOOK` | Hedef Compose uygulamasının authenticated deploy webhook URL'si |
| Secret | `COOLIFY_TOKEN` | Sadece deploy yetkili bearer token |
| Environment | `production` | Deployment secrets kapsamı; anında otomatik deploy için required-reviewer onayı kapalı olmalı |

Deploy gerektiren `main` push'larında workflow tüm zorunlu test/build işleri başarılı olduktan sonra `COOLIFY_WEBHOOK` ve `COOLIFY_TOKEN` ile Coolify deploy'unu başlatır. GHCR push için workflow `GITHUB_TOKEN` kullanır. Private paketlerde Coolify host'unun GHCR `read:packages` yetkisi gerekir.

## Geri dönüş ve izleme

- Sıfırdan kurulumda önceki PG volume'u veya canlı veri cutover'ı yoktur. Herhangi bir şema/deploy geri dönüşünden önce named volume için sunucu tarafında yedek al; `docker compose down -v` kullanma.
- Uygulama rollback'inde ilgili commit `main` üzerinde revert edilir; GitHub Actions geri alınmış kaynaktan imaj üretip `main` tag'ini günceller ve deploy webhook'unu tetikler. SHA tag'leri build izlenebilirliği içindir ve mevcut Compose'tan doğrudan seçilemez. Belirli SHA'ya geri dönüş, Compose'ta image ref değişikliği gerektirir.
- Kafka sonrası ilk 24 saat ve 7 günlük pencerede `memory.peak`, `memory.events`, restart sayısı, health, consumer lag ve gecikme kontrol edilir. Consumer lag'in 10 dakika içinde olağan seviyeye dönmesi hedef olarak kullanılır; taban trafik görüldüğünde eşik doğrulanır.
- Debezium slot WAL kontrolü ve olay sonrası prosedür için [`debezium/DEBEZIUM.md`](../../docs/operations/debezium/DEBEZIUM.md) runbook'unu uygula. Grafana Cloud şu anda PostgreSQL slot metriklerini almıyor; otomatik alarm için Alloy içine gömülü PostgreSQL exporter'ı least-privilege izleme rolüyle eklemek gerekir. Slot başına `safe_wal_size` 512 MiB altına indiğinde uyarı, 256 MiB altına indiğinde kritik aksiyon hedeflenir; `wal_status` `unreserved` veya `lost` ise acil müdahale gerekir.
