# randomuser-api-restclient

A Spring Framework RestClient implementation of the randomuser-api client.

## What it does

This module provides an alternative, synchronous implementation of the existing
randomuser-api client contract, built on Spring's RestClient with an explicit JDK
HTTP transport. It preserves the existing call surface, query encoding, typed and
raw-map responses, configuration, and error contract, without requiring a Spring
application context, beans, or dependency injection.

## Why use it

Use this module when you already use Spring Framework and want the randomuser-api
client to run on RestClient, while keeping the same plain-Java client API.

## Usage

Add the dependency:

```xml
<dependency>
    <groupId>xyz.opcal.tools</groupId>
    <artifactId>randomuser-api-restclient</artifactId>
    <version>2.0.0-SNAPSHOT</version>
</dependency>
```

When importing `randomuser-api-bom`, omit the version and let the BOM supply it.

Select the implementation explicitly:

```java
RandomUserClient client = RandomUserClient.builder()
        .implementation(SpringRandomUserRestClientFactory.class)
        .build();

RandomuserResponse response = client.random(RandomuserRequest.builder().build());
Map<String, Object> versioned = client.random(ApiVersion.V1_1, Map.of("seed", "test123"));
```

The implementation is also registered through the Java service-loader contract, so
service discovery finds it on the classpath, and the `randomuser.client.impl`
system property can select `xyz.opcal.tools.client.impl.SpringRandomUserRestClientFactory`.

Configure the API base URL and timeout through the existing builder:

```java
RandomUserClient client = RandomUserClient.builder()
        .apiUrl("https://randomuser.me/")
        .timeout(Duration.ofSeconds(10))
        .implementation(SpringRandomUserRestClientFactory.class)
        .build();
```

A supplied timeout governs connection and request waits; when no timeout is
supplied, transport defaults apply.

## Errors

Failures surface as `RandomUserApiException`. HTTP errors preserve the status and
raw response body; transport, timeout, and decoding failures use status `-1` with
a `null` body and preserve the cause when available. HTTP 429 is returned
directly; there is no automatic retry.

## Spring setup

None. This is a standalone artifact: no Spring application context, bean
definitions, injection, or auto-configuration is required or provided.
