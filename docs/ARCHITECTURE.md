# Home Organizer backend

**Milestone 1 · Proposed for review** · [Class diagrams](#class-diagrams) · [API](#rest-api) · [Storage](#mongodb) · [Configuration](#configuration) · [Verification](#verification)

One Spring MVC application manages one shared household inventory. A product owns its quantity, category and barcode associations. Scanning first searches this inventory. Only an explicit lookup sends a barcode to Open Food Facts. The user reviews suggestions before creating a product.

The standalone GitHub Pages app remains independent. Camera integration belongs to Milestone 3, household login to Milestone 4 and production deployment to Milestone 5. All paths and commands below describe the proposed implementation.

## Build and packages

`backend/pom.xml` builds the executable JAR `io.github.dominikciborowski:home-organizer-backend:0.0.1-SNAPSHOT` with UTF-8, Java release 25 and the Spring Boot Maven plugin. Commit `backend/mvnw`, `mvnw.cmd` and `.mvn/wrapper/maven-wrapper.properties`. Use the [Spring Boot parent and dependency BOM](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-dependencies/4.2.0/spring-boot-dependencies-4.2.0.pom) without overriding managed versions.

| Selection | Version |
|---|---|
| Temurin JDK / Maven Wrapper distribution | 25 LTS, maintained patch / 3.9.16 |
| Spring Boot parent, starters and plugin | 4.2.0 |
| Spring Framework / Security | 7.1.0 / 7.2.0 |
| Spring Data BOM / MongoDB module / Java driver | 2026.1.0 / 5.2.0 / 5.13.0 |
| Jakarta Validation / Hibernate Validator | 3.1.1 / 9.1.6.Final |
| Jackson BOM | 3.1.8 |
| Springdoc OpenAPI WebMVC UI, explicitly versioned | 3.3.0 |
| JUnit Jupiter / Testcontainers | 6.1.3 / 2.0.5 |
| Maven Compiler / Surefire / Failsafe | 3.16.0 / 3.6.1 / 3.6.1 |
| MongoDB for Compose and integration tests | `mongo:8.0.16` provisional, review image security before use |

Use Boot starters `webmvc`, `data-mongodb`, `validation`, `security`, `actuator` and `restclient` plus `springdoc-openapi-starter-webmvc-ui`. Test scope includes Boot's test, MVC, MongoDB and security test starters, `spring-boot-testcontainers`, `testcontainers-mongodb` and `testcontainers-junit-jupiter`.

`backend/src/main/java/io/github/dominikciborowski/homeorganizer/` contains `HomeOrganizerApplication` with configuration properties scanning. Tests mirror these packages under `backend/src/test/java/`. Place YAML in `backend/src/main/resources/`.

| Package | Contents and responsibility |
|---|---|
| `product` | Controller validates HTTP inputs. Service applies defaults, normalizes values, manages timestamps and maps documents to response records. Spring Data supplies the DAO. |
| `barcode` | Controller and service coordinate external lookup. The client owns provider-specific JSON and HTTP behavior. |
| `config` | Security, index creation, typed provider settings and HTTP client beans. |
| `error` | Domain exceptions and global HTTP error translation. |

Use constructor injection. Only the Spring Data repository needs a project-defined interface. Keep related CRUD, category, barcode and quantity rules together in `ProductService`.

## Class diagrams

The views below describe the same backend. Repeated class names identify the same types. Record components stand for their generated accessors. Framework methods are abbreviated to the operations used here. `Attributes` denotes `Map<String, String>` throughout.

### Inventory request path

```mermaid
classDiagram
direction TB
class ProductController {
  -ProductService productService
  +getProducts() List~ProductResponse~
  +getProduct(String id) ProductResponse
  +getProductByBarcode(String barcode) ProductResponse
  +createProduct(CreateProductRequest request) ResponseEntity~ProductResponse~
  +updateProduct(String id, UpdateProductRequest request) ProductResponse
  +adjustQuantity(String id, AdjustQuantityRequest request) ProductResponse
  +deleteProduct(String id) ResponseEntity~Void~
}
class ProductService {
  -ProductRepository productRepository
  -MongoTemplate mongoTemplate
  +getProducts() List~ProductResponse~
  +getProduct(String id) ProductResponse
  +getProductByBarcode(String barcode) ProductResponse
  +createProduct(CreateProductRequest request) ProductResponse
  +updateProduct(String id, UpdateProductRequest request) ProductResponse
  +adjustQuantity(String id, int delta) ProductResponse
  +deleteProduct(String id) void
}
class ProductRepository {
  <<interface>>
  +findByBarcodesContaining(String barcode) Optional~Product~
}
class MongoRepository {
  <<interface>>
  +findAll() List~T~
  +findById(ID id) Optional~T~
  +existsById(ID id) boolean
  +insert(T entity) T
}
class MongoTemplate {
  +findAndModify(Query query, UpdateDefinition update, FindAndModifyOptions options, Class~T~ type) T
  +findAndRemove(Query query, Class~T~ type) T
}
class Product {
  <<Document>>
  -String id
  -String name
  -String description
  -List~String~ barcodes
  -String category
  -int quantity
  -String unit
  -String location
  -String imageUrl
  -LocalDate expirationDate
  -String notes
  -Attributes attributes
  -Instant createdAt
  -Instant updatedAt
}
ProductController --> ProductService
ProductService --> ProductRepository : reads and insert
ProductRepository --|> MongoRepository : Product and String
ProductRepository --> Product : products collection
ProductService --> MongoTemplate : conditional writes and delete
MongoTemplate ..> Product
ProductService ..> ProductResponse : maps
```

`ProductRepository extends MongoRepository<Product, String>`. Spring Data generates the implementation. The derived query tests exact array membership. `MongoTemplate` allows conditional updates returning the changed document and deletion returning the removed document in one call. A missing delete result gives 404.

### Inventory DTOs

```mermaid
classDiagram
direction TB
class CreateProductRequest {
  <<record>>
  +String name
  +String description
  +List~String~ barcodes
  +String category
  +Integer quantity
  +String unit
  +String imageUrl
  +LocalDate expirationDate
  +String notes
  +Attributes attributes
}
class UpdateProductRequest {
  <<record>>
  +String name
  +String description
  +List~String~ barcodes
  +String category
  +String unit
  +String imageUrl
  +LocalDate expirationDate
  +String notes
  +Attributes attributes
}
class AdjustQuantityRequest {
  <<record>>
  +Integer delta
}
class ProductResponse {
  <<record>>
  +String id
  +String name
  +String description
  +List~String~ barcodes
  +String category
  +int quantity
  +String unit
  +String location
  +String imageUrl
  +LocalDate expirationDate
  +String notes
  +Attributes attributes
  +Instant createdAt
  +Instant updatedAt
  +from(Product product) ProductResponse$
}
ProductController ..> CreateProductRequest
ProductController ..> UpdateProductRequest
ProductController ..> AdjustQuantityRequest
ProductController ..> ProductResponse
ProductResponse ..> Product : copies values
```

### External lookup and configuration

```mermaid
classDiagram
direction TB
class BarcodeController {
  -BarcodeLookupService barcodeLookupService
  +lookupBarcode(String barcode) BarcodeLookupResponse
}
class BarcodeLookupService {
  -OpenFoodFactsClient openFoodFactsClient
  -BarcodeLookupProperties properties
  +lookupBarcode(String barcode) BarcodeLookupResponse
}
class OpenFoodFactsClient {
  -RestClient restClient
  +lookup(String barcode) Optional~BarcodeLookupResponse~
}
class BarcodeLookupResponse {
  <<record>>
  +String barcode
  +String name
  +String description
  +String brand
  +String category
  +String imageUrl
  +String source
}
class BarcodeLookupProperties {
  <<ConfigurationProperties>>
  +boolean enabled
  +Duration connectTimeout
  +Duration readTimeout
  +OpenFoodFacts openFoodFacts
}
class OpenFoodFacts {
  <<record>>
  +URI baseUrl
  +String userAgent
}
class BarcodeClientConfig {
  +openFoodFactsRestClient(RestClient.Builder builder, BarcodeLookupProperties properties) RestClient
}
class MongoIndexConfig {
  +productIndexes(MongoTemplate template) ApplicationRunner
}
class SecurityConfig {
  +securityFilterChain(HttpSecurity http) SecurityFilterChain
}
BarcodeController --> BarcodeLookupService
BarcodeLookupService --> OpenFoodFactsClient
BarcodeLookupService --> BarcodeLookupProperties
BarcodeLookupProperties *-- OpenFoodFacts
OpenFoodFactsClient ..> BarcodeLookupResponse
OpenFoodFactsClient --> RestClient
BarcodeClientConfig ..> RestClient : builds
BarcodeClientConfig ..> BarcodeLookupProperties
MongoIndexConfig ..> MongoTemplate
MongoIndexConfig ..> Product
SecurityConfig ..> SecurityFilterChain
```

Use a synchronous GET to `/api/v2/product/{barcode}.json` with a configured User-Agent and selected fields `product_name,generic_name,brands,categories_tags,image_front_url`. Map available fields to suggestions, including one category and source `OPEN_FOOD_FACTS`. The client distinguishes an unknown product from a malformed provider response. It has no database dependency.

### Error handling

```mermaid
classDiagram
direction TB
class GlobalExceptionHandler {
  <<RestControllerAdvice>>
  +handleProductNotFound(ProductNotFoundException ex) ProblemDetail
  +handleDuplicateBarcode(DuplicateBarcodeException ex) ProblemDetail
  +handleQuantityConflict(QuantityConflictException ex) ProblemDetail
  +handleBarcodeNotFound(BarcodeNotFoundException ex) ProblemDetail
  +handleLookupUnavailable(BarcodeLookupUnavailableException ex) ProblemDetail
  +handleValidation(MethodArgumentNotValidException ex) ProblemDetail
  +handleParameter(HandlerMethodValidationException ex) ProblemDetail
  +handleUnreadableBody(HttpMessageNotReadableException ex) ProblemDetail
  +handleDatabase(DataAccessResourceFailureException ex) ProblemDetail
  +handleUnexpected(Exception ex) ProblemDetail
}
ProductService ..> ProductNotFoundException
ProductService ..> DuplicateBarcodeException
ProductService ..> QuantityConflictException
BarcodeLookupService ..> BarcodeNotFoundException
BarcodeLookupService ..> BarcodeLookupUnavailableException
RuntimeException <|-- ProductNotFoundException
RuntimeException <|-- DuplicateBarcodeException
RuntimeException <|-- QuantityConflictException
RuntimeException <|-- BarcodeNotFoundException
RuntimeException <|-- BarcodeLookupUnavailableException
GlobalExceptionHandler ..> RuntimeException : handles domain failures
GlobalExceptionHandler ..> ProblemDetail : returns
```

## REST API

The table gives method names with parameters in the diagrams above. Paths contain all parameters. There are no query parameters. Requests with bodies and successful data responses use JSON. The list includes zero-quantity products and has no ordering guarantee. The frontend sorts, groups and filters locally.

| Method and path | Controller | Service | Body → success response | HTTP outcomes |
|---|---|---|---|---|
| GET `/api/products` | `ProductController.getProducts` | `ProductService.getProducts` | none → `ProductResponse[]` | 200, including `[]` |
| GET `/api/products/{id}` | `ProductController.getProduct` | `ProductService.getProduct` | none → `ProductResponse` | 200, 400, 404 |
| POST `/api/products` | `ProductController.createProduct` | `ProductService.createProduct` | `CreateProductRequest` → `ProductResponse` | 201 with `Location: /api/products/{id}`, 400, 409 |
| PUT `/api/products/{id}` | `ProductController.updateProduct` | `ProductService.updateProduct` | `UpdateProductRequest` → `ProductResponse` | 200, 400, 404, 409 |
| DELETE `/api/products/{id}` | `ProductController.deleteProduct` | `ProductService.deleteProduct` | none → empty | 204, 400, 404 |
| PATCH `/api/products/{id}/quantity` | `ProductController.adjustQuantity` | `ProductService.adjustQuantity` | `AdjustQuantityRequest` → `ProductResponse` | 200, 400, 404, 409 |
| GET `/api/products/barcode/{barcode}` | `ProductController.getProductByBarcode` | `ProductService.getProductByBarcode` | none → `ProductResponse` | 200, 400, 404 |
| GET `/api/barcodes/{barcode}/lookup` | `BarcodeController.lookupBarcode` | `BarcodeLookupService.lookupBarcode` | none → `BarcodeLookupResponse` | 200, 400, 404, 503 |

### Input and response rules

- Validate `id` as a canonical UUID string. Apply the same barcode normalization to writes and path parameters. Use one URL-encoded path segment.
- POST accepts `{"name":"Whole milk"}`. Only the name is required. Generate ID, location and both timestamps on the server. An absent quantity defaults to one. Explicit zero is valid.
- PUT replaces all editable details. Omitted optional details reset to null or the defaults below. Reject quantity and server-managed fields. DELETE permanently removes the document and frees its barcodes.
- PATCH accepts `{"delta":-1}` or another nonzero integer in [−2147483647, 2147483647]. The controller passes the validated integer to the service.
- Apply Jakarta Validation to bodies and method parameters. Reject unknown fields and numeric coercion from strings or fractions. Normalize before checking blank values. Use ISO dates, including past dates.
- Internal barcode retrieval never calls a provider. External lookup returns suggestions only. Fields other than barcode and source can be null. Map brand to `attributes.brand` on review. Unknown products return 404. Disabled lookup, timeouts, rate limits and provider failures return 503. Manual creation remains available.

### Errors

Return RFC 9457 `application/problem+json` with stable `code` and optional field-level `errors`. Handle malformed JSON, invalid parameters and validation failures as 400. Map missing resources to 404 and barcode or quantity conflicts to 409. Shared failures include unavailable storage (503), unexpected errors (500) and security denials (401 or 403 as applicable). Preserve standard MVC statuses such as 405 and 415. Security handlers use the same structure outside MVC. Keep credentials, stack traces and raw provider or database errors out of responses.

```json
{
  "type": "urn:home-organizer:error:quantity-conflict",
  "title": "Quantity adjustment rejected",
  "status": 409,
  "detail": "There are too few items to remove that amount.",
  "instance": "/api/products/550e8400-e29b-41d4-a716-446655440000/quantity",
  "code": "QUANTITY_CONFLICT"
}
```

## MongoDB

Database `home_organizer` has one application collection, `products`. The following example uses Extended JSON. The response exposes `_id` as `id` and outputs timestamps as UTC ISO strings.

```json
{
  "_id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Whole milk",
  "description": null,
  "barcodes": ["0012345678905", "MILK-1L"],
  "category": "Groceries",
  "quantity": 3,
  "unit": "pcs",
  "location": "default",
  "imageUrl": null,
  "expirationDate": "2027-01-15",
  "notes": null,
  "attributes": {"volume": "1 L"},
  "createdAt": {"$date": "2026-12-14T10:00:00Z"},
  "updatedAt": {"$date": "2026-12-14T10:00:00Z"}
}
```

| Properties | Storage and constraints |
|---|---|
| `_id`, `location` | UUID stored as string, fixed location `default` |
| `name`, `category`, `unit` | Trimmed strings, maximum lengths 150, 100 and 30. Nonblank name. Blank category and unit default to `Uncategorized` and `pcs`. |
| `quantity` | BSON int32, 0 to 2147483647. Keep the product at zero. |
| `barcodes` | Default `[]`. Up to 50 nonblank strings of at most 128 characters each. Reject control characters, slash, backslash and path segments `.` or `..`. |
| `description`, `notes`, `imageUrl` | Nullable strings, maximum lengths 2000, 5000 and 2048. Require absolute HTTP(S) image URLs with a host. |
| `expirationDate` | Nullable `LocalDate` converted to ISO `YYYY-MM-DD` string without timezone conversion |
| `attributes` | Default `{}`. Up to 50 string pairs, nonblank keys up to 100 characters, values up to 500. Reject dots, NUL and leading dollar signs in keys. |
| `createdAt`, `updatedAt` | BSON dates from UTC instants. Preserve creation time and update modification time on every write. |

### Indexes and barcode ownership

Keep MongoDB's default unique `_id` index. At startup `MongoIndexConfig` uses Spring Data index operations to ensure this second index before readiness. Fail startup if creation fails.

```javascript
db.products.createIndex(
  { barcodes: 1 },
  {
    name: "uk_products_barcodes",
    unique: true,
    partialFilterExpression: { "barcodes.0": { $exists: true } }
  }
)
```

The partial filter excludes missing and empty arrays. Each nonempty array contributes its values to a unique multikey index. Any number of products can have no barcode. Trim and deduplicate within a product because MongoDB enforces uniqueness across documents. Preserve case and leading zeros. On concurrent claims, only one write succeeds. Translate duplicate keys for this named index to `409 DUPLICATE_BARCODE`. Test both membership queries and index use with the nonempty predicate where needed.

### Concurrent writes

For a signed delta `d`, match `_id` and the following quantity condition in a single `findAndModify` with upsert disabled and return-new enabled.

| Adjustment | Required current quantity |
|---|---|
| Remove, `d < 0` | `quantity >= -d` |
| Add, `d > 0` | `quantity <= Integer.MAX_VALUE - d` |

Apply `$inc` to quantity and `$currentDate` to updatedAt in that operation. MongoDB rechecks the predicate at write time. Two devices removing the final item yield one success and one conflict. On no match, use `existsById` to distinguish 404 from 409. A simultaneous delete can affect this diagnostic but cannot violate the bounds. No transaction or prior quantity read is required.

PUT uses `$set` for editable fields and `$currentDate` for the timestamp, leaving quantity untouched. Simultaneous detail edits use last-write-wins. A delta is **not idempotent**. After a lost response, refresh before repeating it.

## Configuration

Proposed `backend/src/main/resources/application.yml`. The second YAML document activates only with the explicit `local` profile.

```yaml
spring:
  application:
    name: home-organizer-backend
  mongodb:
    uri: ${MONGODB_URI:mongodb://localhost:27017/home_organizer}
  mvc:
    problemdetails:
      enabled: true
  jackson:
    deserialization:
      fail-on-unknown-properties: true
      accept-float-as-int: false

server:
  address: ${SERVER_ADDRESS:127.0.0.1}
  port: ${SERVER_PORT:8080}
  servlet:
    session:
      timeout: ${SESSION_TIMEOUT:12h}
      cookie:
        http-only: true
        secure: ${SESSION_COOKIE_SECURE:true}
        same-site: lax
  error:
    include-message: never
    include-stacktrace: never
    include-binding-errors: never

app:
  barcode-lookup:
    enabled: ${BARCODE_LOOKUP_ENABLED:true}
    connect-timeout: ${BARCODE_CONNECT_TIMEOUT:2s}
    read-timeout: ${BARCODE_READ_TIMEOUT:4s}
    open-food-facts:
      base-url: ${OPEN_FOOD_FACTS_BASE_URL:https://world.openfoodfacts.org}
      user-agent: "${OPEN_FOOD_FACTS_USER_AGENT:HomeOrganizer/0.0.1 (https://github.com/dominik-ciborowski/home-organizer)}"

management:
  endpoints:
    web:
      exposure:
        include: health
  endpoint:
    health:
      show-details: never
  health:
    mongo:
      enabled: true

springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false

logging:
  level:
    root: ${LOG_LEVEL_ROOT:INFO}
    io.github.dominikciborowski.homeorganizer: ${LOG_LEVEL_APP:INFO}
    org.springframework.data.mongodb: WARN
    org.mongodb.driver: WARN

---
spring:
  config:
    activate:
      on-profile: local
server:
  address: 127.0.0.1
  servlet:
    session:
      cookie:
        secure: false
springdoc:
  api-docs:
    enabled: true
  swagger-ui:
    enabled: true
    path: /swagger-ui.html
    operations-sorter: method
    tags-sorter: alpha
logging:
  level:
    io.github.dominikciborowski.homeorganizer: DEBUG
```

Bind `app.barcode-lookup` via validated `@ConfigurationProperties`. Require positive timeouts, an absolute provider URL and nonblank user agent. Configure the HTTP request factory with both timeouts. Disable external calls with `BARCODE_LOOKUP_ENABLED=false` to keep all barcodes local.

Spring Boot loads packaged defaults, then applicable profile and external files. Set `SPRING_CONFIG_ADDITIONAL_LOCATION=optional:file:/config/` to add a mounted `/config/application.yml` without replacing the default search paths. Environment variables such as `SPRING_MONGODB_URI` override YAML directly. Command-line properties take precedence over environment variables. Placeholder aliases such as `MONGODB_URI` apply when the corresponding YAML value contains that placeholder. Restart to pick up changes without rebuilding. Keep credentials outside Git.

**Security boundary.** Outside `local`, deny application access until household authentication is configured. Expose only minimal health status. In `local`, permit loopback development requests to the API and documentation, restrict CSRF exemptions to local JSON API calls and avoid permissive CORS. Reject non-loopback local bindings even if overridden. Never expose this profile through a public proxy. Milestone 4 adds session login, configured accounts with BCrypt hashes and CSRF protection for authenticated writes.

## Local development

Use JDK 25, Docker with Compose and the committed Maven Wrapper. The root `docker-compose.yml` will run only MongoDB with `127.0.0.1:${MONGODB_PORT:-27017}:27017`, persistent `mongodb_data:/data/db` and a `mongosh` ping health check. This unauthenticated database assumes a trusted local machine. When changing the host port, update `MONGODB_URI` too.

```bash
docker compose up -d --wait mongodb
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

On Windows use `mvnw.cmd`. At `http://127.0.0.1:8080` check `/actuator/health`, explore `/swagger-ui.html` and inspect `/v3/api-docs`. Verify an empty inventory at `/api/products`. Stop the application and run `docker compose down` from the repository root to retain the volume.

## Verification

Run `./mvnw clean verify` from `backend/`. Surefire runs `*Test` unit and MVC tests. Bind Failsafe to integration-test and verify for `*IT`. Use a disposable MongoDB Testcontainer with Spring Boot service connections, isolated from the developer volume.

| Test scope | Evidence required |
|---|---|
| JUnit, AssertJ and Mockito | Defaults, normalization, DTO mapping, date round-trips across timezones, invalid IDs and integer boundaries |
| MockMvc and full API tests | All eight contracts, creation Location, empty list, replacement semantics, deletion, problem bodies and strict JSON types |
| MongoDB integration | Required index, multiple empty arrays, exact matches on every barcode, leading zeros, duplicate rejection, self-update, release on deletion |
| Concurrency | Synchronize competing writes. Verify one owner per barcode, no lost increments, no underflow or overflow, one successful final removal and preservation of quantity during PUT |
| MockRestServiceServer and client failure tests | Success, missing fields, unknown code, disabled lookup, malformed payloads, throttling, simulated timeout, no persistence or live provider requirement |
| Context and security | External property binding, invalid startup settings, local restrictions, default denial, minimal health, local Swagger and OpenAPI paths |

### GitHub Actions

Proposed `.github/workflows/backend-ci.yml` runs on pushes to any branch and pull requests into `main` affecting `backend/**`, `docker-compose.yml` or the workflow itself. Include manual dispatch. Use `ubuntu-24.04`, read-only contents permission and a 20-minute timeout.

1. Check out the commit and install Temurin 25 with Maven caching keyed by `backend/pom.xml`. Pin official actions to reviewed commit SHAs.
2. Check Docker availability and wrapper executability. Run `./mvnw --batch-mode --no-transfer-progress clean verify` in `backend/`.
3. Verify the executable JAR contains the Boot launcher and application classes. Upload Surefire and Failsafe reports on failure. Fail the job on test or packaging errors.

The workflow requires neither a running household database nor a frontend build. It performs no deployment.

## Review and limitations

Whole units, last-write-wins detail editing and single-segment barcodes are deliberate MVP limits. External lookup sends the requested code to a third party and coverage varies. Production login and deployment remain separate milestones. Before implementation, confirm the proposed constraints. During implementation, verify a maintained MongoDB patch, action SHAs, dependency resolution, actual Boot property binding and integration tests. Keep these diagrams and the generated OpenAPI contract aligned with the code.
