# Multiple `@SpringQueryMap` parameters are silently dropped (OpenFeign repro)

Minimal, runnable reproduction for
**[spring-cloud/spring-cloud-openfeign#1471](https://github.com/spring-cloud/spring-cloud-openfeign/issues/1471)**.

When a Feign method declares **two or more** `@SpringQueryMap` parameters, only the **first** one is
encoded into the query string. The rest are dropped **silently** — no warning, no exception, no log
line. The caller gets a normal HTTP 200 and has no way to notice that half of its query conditions
never left the process.

## Versions

| | |
|---|---|
| Spring Cloud | `2025.1.3` |
| spring-cloud-openfeign | `5.1.x` |
| Spring Boot (BOM only) | `4.1.1` |
| JDK | `17+` (verified on 21) |

## Run it

```bash
mvn -q compile exec:java
```

No Spring context, no MockWebServer, no external services: the reproduction starts a JDK
`com.sun.net.httpserver.HttpServer`, records the raw query string that actually arrives, and prints
the difference.

## What it does

```java
public interface UserClient {

    @GetMapping("/users")
    String list(@SpringQueryMap UserQuery query,        // name, status
                @SpringQueryMap PageRequest page);     // current, size
}
```

Called as `client.list(new UserQuery("alice", 1), new PageRequest(1L, 20L))`.

## Output

```
queryMapIndex recorded by the contract : 0
Query string that reached the server   : name=alice&status=1
Expected (both maps merged)            : name=alice&status=1&current=1&size=20

RESULT: REPRODUCED - the second @SpringQueryMap parameter was silently dropped.
        No warning, no exception: the caller sees a 200 and cannot tell.
```

Exit code `0` means the bug is still present. Exit code `2` means all query maps were sent — i.e. the
upstream behaviour changed and this reproduction is obsolete.

## Root cause

`QueryMapParameterProcessor#processArgument` records only the first parameter, because
`MethodMetadata` holds a single `queryMapIndex` field:

```java
if (metadata.queryMapIndex() == null) {
    metadata.queryMapIndex(paramIndex);
}
return true;
```

Source:
[QueryMapParameterProcessor.java#L47-L50](https://github.com/spring-cloud/spring-cloud-openfeign/blob/5a8589b0c8c3dd9304ee24099ce790534823540b/spring-cloud-openfeign-core/src/main/java/org/springframework/cloud/openfeign/annotation/QueryMapParameterProcessor.java#L47-L50)

Every later `@SpringQueryMap` argument therefore falls into a no-op branch: the contract accepts it,
`RequestTemplate` never sees it, and the request goes out with a partial query. Feign core has the
same single-`@QueryMap` assumption ([openfeign/feign#1504](https://github.com/OpenFeign/feign/issues/1504)).

## Suggested fix

Fail fast during contract parsing, where the second annotation is currently swallowed:

```java
if (metadata.queryMapIndex() == null) {
    metadata.queryMapIndex(paramIndex);
}
else {
    throw new IllegalStateException("Multiple @SpringQueryMap parameters are not supported on "
            + method + "; combine them into a single @SpringQueryMap parameter or use explicit @RequestParam");
}
```

## Workaround

Keep exactly one `@SpringQueryMap` and pass the remaining parameters as explicit `@RequestParam`
(or `@RequestHeader`, etc.). This is what we did in production:

```java
@GetMapping("/users")
String list(@SpringQueryMap UserQuery query,
            @RequestParam long current,
            @RequestParam long size);
```

## Why we cared

In a Spring Cloud Alibaba setup with a gateway in front of a dozen services, paginated queries worked
when a service was called directly but **all query conditions disappeared once the call went through
the gateway** — the provider SQL log simply showed a statement without a `WHERE` clause, and nothing
pointed back to the Feign contract. It took a direct-call vs gateway-call bisect to find it.
