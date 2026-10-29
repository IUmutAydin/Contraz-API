# Grafana Cloud gözlemlenebilirlik

Üretimde Grafana arayüzü ve telemetry storage Grafana Cloud'da bulunur. Sunucuda Alloy collector ayrı bir Coolify Compose resource'unda çalışır; Prometheus, Grafana, Loki ve Promtail Compose servisleri kaldırılmıştır. Alloy değişikliği infrastructure resource'unu deploy etmez. Kafka UI yapılandırması bundan etkilenmez.

## Veri akışı ve mevcut kapsam

| Veri | Kaynak | Toplama ve hedef |
|------|--------|------------------|
| HTTP, HikariCP, JVM, GC ve Micrometer metrikleri | API Gateway, user, debate, file ve notification | Alloy 30 saniyede bir scrape eder ve Grafana Cloud Metrics'e yollar |
| Container logları | Docker Engine | Alloy Docker discovery ile alır, JSON alanlarını işler ve Grafana Cloud Logs'e yollar |
| Request trace'leri | Aynı beş Spring Boot servisi | Servisler OTLP/HTTP ile Alloy'a yollar; Alloy Grafana Cloud Traces'e aktarır |

Scrape yolları gateway'de `/actuator/prometheus`, diğer dört uygulamada `/api/v1/actuator/prometheus` şeklindedir. Uygulama adı, ortam, container ve log seviyesi düşük kardinaliteli etiketlerdir. `traceId` ve `spanId`, Loki'de label değil structured metadata olarak saklanır.

Ortak Config Server trace örneklemesini `%5` yapar. Micrometer Tracing, örneklenen HTTP istekleri için trace/span oluşturur; Spring Boot bunların korelasyon ID'lerini loglara ekler ve JSON console formatı MDC alanlarını taşır. Kafka template ve listener gözlemlemesi ortak config'te açıktır. Beş servis Compose üzerinden Spring Boot'un `management.opentelemetry.tracing.export.otlp.endpoint` ayarıyla `http://alloy:4318/v1/traces` adresine OTLP/HTTP gönderir. HTTP/Hikari/JVM metrikleri Prometheus/Micrometer üzerinden ayrı scrape edilir.

İş event'leri transactional outbox'tan Debezium ile yayımlandığı için uygulama isteğinin trace bağlamı mevcut outbox kaydına ve Kafka header'ına taşınmıyor. Consumer span'leri ayrı ayrı oluşabilir, ancak şu an HTTP isteğinden Debezium consumer'ına kesintisiz tek trace kurulmaz. Bunun için `traceparent` bilgisinin outbox/connector akışına ayrıca eklenmesi gerekir.

**Şu an toplanmayanlar:** host RAM/CPU, container cgroup RAM/CPU, Kafka broker restart/consumer lag ve PostgreSQL WAL/replication-slot metrikleri. Bu veriler için Grafana Cloud'da panel veya alarm tanımlamak tek başına yeterli olmaz; ayrıca metrik kaynağı ve Alloy scrape/exporter yapılandırması gerekir. Mevcut uygulama scrape'i Kafka'nın ya da Docker host'un kaynak tüketimini göstermez.

## Grafana Cloud portalında yapılacaklar

Önce production için kullanacağın Grafana Cloud stack'ini aç ve aşağıdaki adres/kullanıcı bilgilerini **stack'in kendi Details ekranlarından** kopyala. Bölgeye göre host adı ve instance ID değişir; `.env.example` içindeki `xx` değerleri örnektir, gerçek adres değildir.

1. **Metrics:** Stack Overview'da Prometheus kartını açıp **Details** seç. Alloy/remote-write bölümündeki tam URL'yi ve kullanıcı/instance ID'yi kopyala. URL `/api/prom/push` ile biter.
2. **Logs:** Loki kartında **Details** seç. Alloy ile log gönderme bölümündeki tam URL'yi ve kullanıcı/instance ID'yi kopyala. URL `/loki/api/v1/push` ile biter.
3. **Traces:** Stack sayfasındaki **OpenTelemetry** kartından OTLP endpoint URL'sini ve o karta ait instance ID'yi kopyala. Endpoint `/otlp` ile biter. Bu kullanıcı adı metrics veya Loki instance ID'sinden farklı olabilir. Grafana'nın Tempo sorgu URL'sini gönderim endpoint'i olarak kullanma.
4. Stack içindeki **Administration → Cloud access policies** bölümünde stack'e özel tek access policy oluştur:

   | Policy örnek adı | İzinler (scopes) |
   |------------------|------------------|
   | `debate-prod-telemetry-write` | `metrics:write`, `logs:write`, `traces:write` |

   Bu policy için tek token üret. Bu kurulum yalnız veri gönderdiği için `read`, `delete`, admin veya Grafana UI yönetim izni verme. Token oluşturulunca yalnızca bir kez gösterilir; güvenli yere kopyala. Alloy aynı token'ı metrics, logs ve traces gönderiminde kullanır. Grafana Cloud access policy kapsamı ve token oluşturma adımları [resmi dokümanda](https://grafana.com/docs/grafana-cloud/platform/security-and-account-management/security-and-access/authentication-and-permissions/access-policies/create-access-policies/) açıklanıyor.

Metrics kartındaki remote-write URL/kullanıcı bilgileri ve Loki URL/kullanıcı bilgisi Cloud Portal'dan alınır; Grafana'nın [Prometheus entegrasyon rehberi](https://grafana.com/docs/grafana-cloud/send-data/metrics/metrics-prometheus/prometheus-config-examples/integration-guide/) ve [Logs kimlik doğrulama rehberi](https://grafana.com/docs/grafana-cloud/send-data/logs/authenticate-to-query-logs/) bu kaynak ekranlarını tarif eder. OTLP exporter, `/otlp` endpoint'i ve Basic Auth ile gönderimi destekler; Alloy örneği için [resmi exporter dokümanına](https://grafana.com/docs/grafana-cloud/send-data/alloy/reference/components/otelcol/otelcol.exporter.otlphttp/) bak.

## Coolify Compose ortam değişkenleri

Coolify'daki Compose uygulamasının Environment/Secrets bölümüne değerleri gir. `*_TOKEN` değerlerini secret olarak işaretle. Token'ları repo, `.env.example`, workflow logları veya image build args içine koyma.

| Değişken | Coolify değeri |
|----------|----------------|
| `GRAFANA_CLOUD_PROMETHEUS_URL` | Metrics Details ekranındaki remote-write URL'si, `/api/prom/push` dahil |
| `GRAFANA_CLOUD_PROMETHEUS_USERNAME` | Prometheus instance ID |
| `GRAFANA_ALLOY_SERVER_TOKEN` | Alloy'un metrics, logs ve traces gönderimi için `metrics:write`, `logs:write`, `traces:write` izinlerini içeren token (**secret**) |
| `GRAFANA_CLOUD_LOKI_URL` | Loki Details ekranındaki push URL'si, `/loki/api/v1/push` dahil |
| `GRAFANA_CLOUD_LOKI_USERNAME` | Loki/logs instance ID |
| `GRAFANA_CLOUD_OTLP_ENDPOINT` | OpenTelemetry kartındaki OTLP endpoint'i, `/otlp` dahil |
| `GRAFANA_CLOUD_OTLP_USERNAME` | OpenTelemetry kartındaki OTLP instance ID |

Uygulama container'ları trace'leri Grafana Cloud'a doğrudan değil, predefined `contraz-prod` ağı içindeki `alloy:4318/v1/traces` adresine yollar. Alloy Compose bu network'e `alloy` alias'ıyla katılır; uygulama exporter endpoint'ini değiştirmek gerekmez. `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` ve `..._TRANSPORT` uygulama resource'larının runtime ayarıdır. Metrics, logs ve OTLP Cloud kimlik bilgileri yalnız Alloy'a verilir. `4317`, `4318` ve Alloy yönetim portu `12345` için public port/Traefik router açma; Compose'ta Alloy portları host'a publish edilmez.

Alloy ayrı Compose resource'unda resmi `grafana/alloy:v1.19.1` image'ıyla çalışır. Config, Compose top-level `configs` tanımıyla `./monitoring/alloy/config.alloy` repository dosyasından container'a aktarılır. Yeni Coolify Compose kaynağında `docker-compose.alloy.yaml` seçilmeli, repository checkout'unun config kaynağını içerdiği ve predefined `contraz-prod` ağına bağlandığı doğrulanmalı; Compose içindeki `alloy` alias'ı korunmalıdır. Grafana Cloud shared variable'ları yalnız bu kaynağa developer view shared-reference biçiminde bağlanır. `DEPLOYMENT_ENVIRONMENT` yalnız Loki container loglarına ortam etiketi ekler ve Compose'ta `production` varsayılanını kullanır. Grafana Cloud credentials eksikse Compose zorunlu env kontrolü deploy'u durdurur.

Loki'de `service` etiketi Compose servis adından alınır. Coolify Dockerfile application kaynaklarında Compose servis değeri kaynak UUID'si ve deployment zamanını içeriyorsa Alloy bunu Coolify'ın `coolify.serviceName` etiketiyle değiştirir. Böylece `service` etiketi deployment'lar arasında okunabilir kalırken `container` etiketi gerçek, deployment'a özgü container adını korur. Uygulama container adlarını sabitlemeyin; Coolify rolling update sırasında eski ve yeni container'ı birlikte çalıştırabilmelidir.

## Deploy sonrası doğrulama

1. Coolify'dan Compose deploy et ve Alloy container'ının `healthy` olduğunu doğrula. Alloy loglarında `401`/`403`, invalid scope, rejected sample/span veya sürekli retry olup olmadığını kontrol et.
2. Grafana Cloud **Explore → Metrics** içinde `up` sorgusunu çalıştır; beş servisin hedeflerini gör. Sonra `jvm_memory_used_bytes` ve `hikaricp_connections_active` gibi uygulama metriklerini ara. Metrik adı listede farklıysa Metrics browser'dan `jvm_`/`hikaricp_` ile ara.
3. **Explore → Logs** içinde `{environment="production"}` ile logları bul; `service` ve `container` alanlarından servisi daralt. Trace alanları label değildir, structured metadata olarak log detayında görünür.
4. **Explore → Grafana Cloud Traces/Tempo** içinde servis adını ve yakın zaman aralığını seçerek trace geldiğini doğrula. Grafana Cloud stack'lerinde Tempo data source hazır gelir; [Grafana Cloud Tempo data source dokümanı](https://grafana.com/docs/grafana-cloud/connect-externally-hosted/data-sources/tempo/configure-tempo-data-source/) bu varsayılanı açıklar.
5. Log satırından trace'e tıklayabilmek için Cloud Grafana'da **Connections → Data sources → Loki → Additional settings → Derived fields** bölümünde `trace_id` alanını eşleştir, **Internal link** aç ve Tempo data source'u seç. Alloy mevcut config'te trace ID'yi `trace_id` structured metadata alanına yazar. Derived field eşlemesi Loki–Tempo korelasyonunun Cloud UI tarafındaki adımıdır; [Grafana trace-to-logs rehberi](https://grafana.com/docs/grafana/latest/datasources/tempo/configure-tempo-data-source/configure-trace-to-logs/) alan/bağlantı ayarlarını gösterir. Provisioned Loki kaynağı düzenlemeye kapalıysa düzenlenebilir kopya oluştur veya Grafana Cloud destek akışını kullan.

## Dashboard ve alarm başlangıcı

Mevcut telemetry ile şu paneller kurulabilir:

- HTTP istek hızı, p95 latency ve 5xx oranı.
- Hikari active/idle/pending bağlantıları ve timeout sayısı.
- JVM heap kullanımı, GC pause ve thread sayısı.
- Loki log hacmi, error seviyesi ve trace ID ile ilişkili kayıtlar.
- Alloy remote-write/exporter hataları.

Şimdilik host/container RAM, Kafka restart/consumer lag ve PostgreSQL WAL/replication-slot alarmlarını kurma; bu metrikler toplanmıyor. Sunucu ve container belleği özellikle izlenecekse, ek collector/exporter ihtiyacını kaynak bütçesiyle birlikte ayrıca kararlaştırmak gerekir. Grafana Cloud dashboard ve alarm kuralları portalda kalır. Veri retention ve plan kotaları mevcut Grafana Cloud stack/plan ekranından kontrol edilmelidir.

Alloy Docker socket'i `/var/run/docker.sock` üzerinden read-only mount ile okur ve log pozisyonlarını kendi Compose resource'una ait `alloy_data` volume'unda saklar. Infrastructure Compose Alloy socket erişimini veya volume'unu yönetmez. Docker socket hassas bir host arayüzüdür; erişimi yalnız bu Alloy servisiyle sınırlı tut.
