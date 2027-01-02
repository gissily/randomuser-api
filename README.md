# randomuser-api
java api client for randomuser.me

## maven
```xml
    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>xyz.opcal.tools</groupId>
                <artifactId>randomuser-api-bom</artifactId>
                <version>${randomuser-api.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>
```

## Migrating to 2.0.0

The implementation classes were renamed so that every name says whose client it is
(`<Library>RandomUserClient[Factory]`). The public facade (`RandomUserClient`), the
request/response models, the exception contract, and the selection precedence are
unchanged.

| Module | Previous name | 2.0.0 name |
|--------|---------------|------------|
| core (JDK default) | `JDKHttpClientFactory` / `JDKHttpClientImpl` | `JDKRandomUserClientFactory` / `JDKRandomUserClient` |
| openfeign | `OpenFeignRandomUserClientFactory` / `OpenFeignRandomUserClient` | unchanged |
| apachehttpclient | `ApacheHttpClientFactory` / `ApacheHttpClientImpl` | `ApacheHttp5RandomUserClientFactory` / `ApacheHttp5RandomUserClient` |
| jetty | `JettyHttpClientFactory` / `JettyHttpClientImpl` | `JettyRandomUserClientFactory` / `JettyRandomUserClient` |
| restclient | `RestClientFactory` / `RestClientImpl` | `SpringRandomUserRestClientFactory` / `SpringRandomUserRestClient` |

If you selected an implementation by system property or explicit factory class, update the
factory full name; the property key `randomuser.client.impl` itself is unchanged:

```java
// before
System.setProperty("randomuser.client.impl", "xyz.opcal.tools.client.impl.JettyHttpClientFactory");
// 2.0.0
System.setProperty("randomuser.client.impl", "xyz.opcal.tools.client.impl.JettyRandomUserClientFactory");
```

`RandomUserClient.builder().implementation(...)` references must use the new class names.
