# randomuser-api-apachehttpclient

An optional Apache HttpClient 5-backed implementation of the
[randomuser-api](../README.md) client library. It plugs into the core module's open SPI,
so adding this module to your classpath makes `RandomUserClient.builder().build()`
resolve to the Apache HttpClient 5 client automatically.

## Why use it

Use this module when you want to run on Apache HttpClient 5 instead of the built-in JDK
`HttpClient` default — for example to reuse Apache's pooled connection management and
timeout configuration across your service.

## Usage

Add the module as a dependency:

```xml
<dependency>
    <groupId>xyz.opcal.tools</groupId>
    <artifactId>randomuser-api-apachehttpclient</artifactId>
    <version>2.0.0-SNAPSHOT</version>
</dependency>
```

Then obtain the client exactly as you would from the core module:

```java
RandomUserClient client = RandomUserClient.builder().build();
RandomuserResponse response = client.random(RandomuserRequest.builder().build());
```

The returned client is the Apache HttpClient 5-backed implementation, reusing the core
module's POJO models (`RandomuserResponse`, `User`, ...) and the same `random(...)`
method surface:

- `random(RandomuserRequest)` → typed `RandomuserResponse` (latest API, `GET /api`);
- `random(ApiVersion, RandomuserRequest)` → raw `Map<String,Object>` (versioned, `GET /api/{api}/`);
- `random(ApiVersion, Map<String,Object>)` → raw `Map<String,Object>` (versioned).

The API base URL and timeout are configured through the builder; the timeout becomes the
Apache connect timeout and the per-request response timeout. Every transport and HTTP
failure — timeouts, I/O errors, non-200 responses (including HTTP 429), and malformed
JSON — is reported as the core module's `RandomUserApiException`.

## SPI auto-discovery

The factory `ApacheHttp5RandomUserClientFactory` is registered via
`META-INF/services/xyz.opcal.tools.client.RandomUserClientFactory`, so it is discovered by
the core module's `ServiceLoader`-based selection. No manual wiring is required.

## Explicit and property-based selection

You can also select the implementation deterministically, using the same precedence defined by
the core module (explicit class > system property `randomuser.client.impl` > SPI discovery > JDK
hardcoded fallback):

```java
// Explicit by factory class
RandomUserClient c1 = RandomUserClient.builder()
        .implementation(ApacheHttp5RandomUserClientFactory.class).build();

// Via system property (factory full name)
System.setProperty("randomuser.client.impl",
        "xyz.opcal.tools.client.impl.ApacheHttp5RandomUserClientFactory");
RandomUserClient c2 = RandomUserClient.builder().build();
```

## Coexistence with the JDK default

When both `randomuser-api-core` and `randomuser-api-apachehttpclient` are on the classpath,
resolution follows the core module's selection precedence:

1. an explicit class via `builder().implementation(...)` wins;
2. otherwise the system property `randomuser.client.impl` wins;
3. otherwise the single SPI-registered implementation (Apache HttpClient 5) is used;
4. with no implementation module registered at all, the built-in JDK `HttpClient` is used as
   the hardcoded fallback.

The JDK factory is intentionally **not** registered via SPI, so it never competes with a
classpath implementation.