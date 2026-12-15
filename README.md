# Home Organizer

Keep track of what you own, how much is left and what needs replacing. The backend supports household items with or without barcodes. Zero-quantity items stay visible until you delete them.

**Milestone 1 delivers the REST API.** Use Swagger to try it. The Vue interface and camera scanner are later milestones.

> Anyone who can reach the API can read, change and delete the entire inventory. Keep it on loopback or a trusted private network such as Tailscale. Never expose it to the public internet.

## Run locally

Install JDK 25 and Docker with the Compose plugin. From the repository root run

```sh
docker compose up -d --wait mongodb
cd backend
./mvnw spring-boot:run
```

On Windows use `.\mvnw.cmd`. The wrapper downloads Maven on first use.

- [Swagger UI](http://127.0.0.1:8080/swagger-ui.html) and [OpenAPI JSON](http://127.0.0.1:8080/v3/api-docs)
- [Inventory](http://127.0.0.1:8080/api/products) and [health](http://127.0.0.1:8080/actuator/health)

Try `POST /api/products` with `{"name":"AA batteries","quantity":4}`. Use the returned ID in `PATCH /api/products/{id}/quantity` with `{"delta":-1}`. A PUT replaces item details while preserving the current quantity.

Stop the backend with Ctrl+C. From the root, `docker compose down` preserves the MongoDB volume.

## Test and package

With Docker running, execute from `backend/`

```sh
./mvnw clean verify
java -jar target/home-organizer-backend-0.0.1-SNAPSHOT.jar
```

Tests use an isolated MongoDB Testcontainer and simulated provider responses. The packaged app needs the regular MongoDB service. Stop any previous server on the same port first.

## Configure

[application.yml](backend/src/main/resources/application.yml) contains the defaults. Set environment variables before startup or point `SPRING_CONFIG_ADDITIONAL_LOCATION` to an external directory such as `optional:file:/config/` containing `application.yml`. Restart to apply changes.

| Setting | Default or use |
|---|---|
| `SERVER_ADDRESS` / `SERVER_PORT` | `127.0.0.1` / `8080` |
| `MONGODB_URI` | `mongodb://localhost:27017/home_organizer` |
| `MONGODB_PORT` | Compose host port, 27017. Update the URI if changing this. |
| `BARCODE_LOOKUP_ENABLED` | `true`. Explicit external lookup sends the barcode to Open Food Facts. Set to `false` to keep codes local. |
| `BARCODE_CONNECT_TIMEOUT` / `BARCODE_READ_TIMEOUT` | `2s` / `4s` |
| `LOG_LEVEL_APP` | `INFO` |

See the [architecture and API contracts](docs/ARCHITECTURE.md) and [changelog](CHANGELOG.md).
