# CLAUDE.md
kullanicilarin girdigi kendine aldiklari notlari hatirlatacak bir uygulama.                                                                                                                                                                                                             │
Kullanicilar bu sistem uzerinden yeni notlar girebilecek. NOtlarini duzenleyebilecek ve silebilecekler.                                                                                                                                                                                 │
Ayni zamanda kullanicilar notlarin ne zaman hatirlatilacagini saniyesi saniyesine belirtebilecekler. Bunun icin ayri bir rest endpointi olabilir. Takvim gibi bir yapi olabilir ve bunun uzerinde tarih belirtip dakikasi ve saniyesi ile birlikte secip setleme yapabilir.
Milyonlarca kullanici birden fazla notlari olusturabilir. Bunun icin hizli calisacak bir veritabanina ihtiyac duyabiliriz. (MongoDB)
Her kullaninin notlarini kontrol ettikten sonra hatirlama zamani geldiginde bu notlari push notification ile gondermeli. Bunun icin bir claude based notification servisi kullanilabilir.
Servis her saniye hangi kullanicinin hangi notlari gormesi gerektigini anlamak icin her saniye kontrol yapmali.
Tamamen bir backend servisi olacak. (Spring Boot)
Uygulama tamamen cloud uzerinde calisacak. Ama hangisinde calisacak onu daha sonra belirleyecegiz. (AWS, GCP, Azure, etc.)


## Code Structure
Service Layer
Repository Layer
Controller Layer
Mapstruct for mapping
spring boot validator for validations
Senior Developer, SOLID principles, clean code, documentation

## Project Status
This is currently an empty project directory for a fast notification system. As the project develops, this file should be updated with actual architecture and commands.

### Build
Maven kullanilacak.
Uygulama jib uzerinden build edilecek.

### Test
Integration tests: Batch islemleri, DB kayitlari, notification gonderme gibi islemler icin testler yazilacak. (Test containers)
Unit tests: Notlarin gonderimindeki hatalari test edilecek, ve business logic test edilecek. (JUnit ve Mockito)
Performance tests: Anlik milyon kullaniciya hizmet verme performansini test edilecek. (Opsiyonel, daha karar verilmedi ama gatling, JMeter veya Cucumber gibi aracalari kullanilabilir.)

### Run Development Server
Docker uzerinden calistiracagiz.
local env icin docker-compose calistiracagiz.
Cloud uzerinde Kubernetes uzerinden calistiracagiz.
Spring Actuator, Prometheus, Grafana gibi aracalari kullanacagiz.
Performans olcmek icin micrometer gibi aracalari kullanacagiz.
Batch islemlerde islemin execute edilme suresini Micrometer uzerinden takip edecegiz.
Gelismis bir loglama aracasi kullanacagiz. (logback, log4j, log4j2, etc.)

## Architecture Overview
Tamamen Java Spring Boot uzerinde calisacak. Son teknolojileri kullanacagiz.
Event gereken durumlarda Kafka kullanilabilir.
Performans gerektiren bir uygulama. Milyonlarca kullaniciya anlik hizmet verecek.
Performans arttirmak icin Redis gibi bir cache kullanilabilir.
Microservice Architecture kullanilabilir. Uygulamanin batch islemler yapacagi duruma gore farkli bir servis olabilir.

### Expected Components for a Notification System

When this project is developed, it will likely include:

1. **Notification Service Core**: Cloud tabanli bir notification servisi
2. **Message Queue/Event System**: Kafka ile mesaj gonderilebilir.
3. **Delivery Channels**: Support for multiple notification channels (email, SMS, push, webhooks)
4. **Storage Layer**: For notification templates, logs, and user preferences
5. **API Layer**: RestFul API ile notlar yonetilebilir (CRUD islemleri).

### Key Considerations

- **Performance**: The "fast" in fast-notification suggests low-latency delivery is a priority
- **Reliability**: Ensure notifications are delivered exactly once with retry mechanisms
- **Scalability**: Design for horizontal scaling to handle high notification volumes
- **Monitoring**: Track delivery rates, failures, and performance metrics

## Development Notes

This file should be updated as the project evolves with:
- Actual build and development commands
- Specific architectural decisions made
- Important configuration details
- Testing strategies
- Deployment procedures

## Optimization Memories
- Buradaki optimizasyonlarin hepsini hatirla

## Monitoring and Troubleshooting Memories
- Grafana dashboardunda suanda calisan batch metriklerini goremiyorum. Bunun neden gelmedigini arastir

## Development Environment
- uygulamayi localimdeki jvm ile calistiriyorum. docker container'i olarak calistirmiyorum.