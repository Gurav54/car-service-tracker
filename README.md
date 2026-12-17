# Car Service Tracker

Microservices learning project: Spring Boot 3.5, Java 21, PostgreSQL, Kafka.

## Prerequisites
- Java 21 (Temurin)
- Maven 3.9+
- Docker Desktop

## Phase 0: local infra start karna

```bash
docker compose up -d
docker compose ps
```

| Cheez       | Address                  | Login                |
|-------------|--------------------------|----------------------|
| PostgreSQL  | localhost:5433           | cst / cst_local_pwd  |
| Kafka       | localhost:9092           | -                    |
| Kafka UI    | http://localhost:8090    | -                    |

### Check karo
```bash
# 6 databases dikhne chahiye (user_db, vehicle_db, ...)
docker exec -it cst-postgres psql -U cst -c "\l"

# Kafka mein test topic banao aur list karo
docker exec -it cst-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --topic test.hello
docker exec -it cst-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

## Services (status)
- [ ] api-gateway
- [ ] user-service
- [ ] vehicle-service
- [ ] service-record-service
- [ ] reminder-service
- [ ] notification-service
- [ ] report-service
