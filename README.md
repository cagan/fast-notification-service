# Fast Notification Service

Kullanıcıların notlarını oluşturup, düzenleyip, silebileceği ve hassas zamanlama ile hatırlatma alabilecekleri bir Spring Boot backend servisi.

## Özellikler

- ✅ Not oluşturma, düzenleme ve silme
- ✅ Saniye hassasiyetinde hatırlatma zamanlaması
- ✅ Her saniye kontrol edilen otomatik bildirim sistemi
- ✅ MongoDB ile yüksek performanslı veri saklama
- ✅ RESTful API endpoints
- ✅ Milyonlarca kullanıcı desteği için optimize edilmiş

## Teknoloji Stack

- **Java 17**
- **Spring Boot 3.2.0**
- **MongoDB** - NoSQL veritabanı
- **Maven** - Dependency management
- **Lombok** - Boilerplate kod azaltma

## Kurulum

### Gereksinimler

- Java 17+
- Maven 3.6+
- MongoDB 4.4+

### MongoDB Kurulumu

#### Docker ile (Önerilen)

```bash
# MongoDB ve Mongo Express'i Docker ile başlat
docker-compose up -d

# Servislerin durumunu kontrol et
docker-compose ps

# Logları görüntüle
docker-compose logs -f mongodb
```

MongoDB arayüzüne erişim: `http://localhost:8081` (Mongo Express)

#### Manuel Kurulum

```bash
# macOS için
brew install mongodb/brew/mongodb-community

# MongoDB'yi başlat
brew services start mongodb/brew/mongodb-community
```

### Projeyi Çalıştırma

```bash
# Bağımlılıkları yükle
mvn clean install

# Uygulamayı başlat
mvn spring-boot:run
```

Uygulama `http://localhost:8080` adresinde çalışacaktır.

## API Endpoints

### Not İşlemleri

| Method | Endpoint | Açıklama |
|--------|----------|----------|
| POST | `/api/notes` | Yeni not oluştur |
| GET | `/api/notes/user/{userId}` | Kullanıcının notlarını listele |
| GET | `/api/notes/{id}` | Belirli bir notu getir |
| PUT | `/api/notes/{id}` | Notu güncelle |
| DELETE | `/api/notes/{id}` | Notu sil |

### Örnek Kullanım

#### Not Oluşturma

```bash
curl -X POST http://localhost:8080/api/notes \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user123",
    "title": "Toplantı Hatırlatması",
    "content": "Yarın saat 14:00 da ekip toplantısı var",
    "reminderTime": "2024-01-15T14:00:00"
  }'
```

#### Kullanıcı Notlarını Listeleme

```bash
curl -X GET http://localhost:8080/api/notes/user/user123
```

## Proje Yapısı

```
src/main/java/com/fastnotification/
├── FastNotificationApplication.java    # Ana uygulama sınıfı
├── config/
│   └── MongoConfig.java               # MongoDB konfigürasyonu
├── controller/
│   └── NoteController.java            # REST API endpoints
├── dto/
│   ├── NoteRequest.java               # İstek DTO'su
│   └── NoteResponse.java              # Yanıt DTO'su
├── model/
│   └── Note.java                      # Not entity sınıfı
├── repository/
│   └── NoteRepository.java            # MongoDB repository
└── service/
    ├── NoteService.java               # Not işlemleri servisi
    └── NotificationService.java       # Bildirim servisi
```

## Önemli Özellikler

### Otomatik Bildirim Sistemi

- `NotificationService` her saniye çalışır (`@Scheduled(fixedRate = 1000)`)
- Zamanı gelmiş notları otomatik olarak tespit eder
- Bildirimi gönderir ve notu "bildirildi" olarak işaretler

### Performans Optimizasyonları

- MongoDB indexleri (`userId`, `reminderTime`)
- Soft delete (notlar silinmez, `isActive` false yapılır)
- Efficient queries ile hızlı veri erişimi

### Gelecek Geliştirmeler

- Email/SMS bildirim entegrasyonu
- WebSocket ile real-time bildirimler
- Kullanıcı yetkilendirme sistemi
- Bildirim geçmişi ve istatistikler

## Monitoring

Uygulama health check endpoint'i: `http://localhost:8080/actuator/health`

## Loglar

Loglar `logs/fast-notification.log` dosyasında saklanır.
