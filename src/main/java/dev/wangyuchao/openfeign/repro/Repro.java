package dev.wangyuchao.openfeign.repro;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import feign.Feign;
import feign.MethodMetadata;
import feign.querymap.BeanQueryMapEncoder;
import org.springframework.cloud.openfeign.support.SpringMvcContract;

/**
 * Minimal, dependency-light reproduction of the multiple-{@code @SpringQueryMap} bug.
 *
 * <p>
 * It starts a JDK {@link HttpServer} (no MockWebServer / no Spring context needed), calls
 * {@link UserClient#list} through a plain Feign client configured with
 * {@link SpringMvcContract}, and prints the query string that actually reached the server.
 *
 * <p>
 * Exit code {@code 0} = bug reproduced (second query map dropped). Exit code {@code 2} =
 * bug NOT reproduced, i.e. the behaviour changed and this repro is obsolete.
 */
public final class Repro {

    private Repro() {
    }

    public static void main(String[] args) throws Exception {
        AtomicReference<String> capturedQuery = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/users", exchange -> {
            capturedQuery.set(exchange.getRequestURI().getRawQuery());
            byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

            // 1) Show what the contract recorded: a single query-map index.
            MethodMetadata metadata = new SpringMvcContract().parseAndValidateMetadata(UserClient.class,
                    UserClient.class.getMethod("list", UserQuery.class, PageRequest.class));

            UserClient client = Feign.builder()
                .contract(new SpringMvcContract())
                .queryMapEncoder(new BeanQueryMapEncoder())
                .target(UserClient.class, baseUrl);

            // 2) Call it with two populated query maps.
            client.list(new UserQuery("alice", 1), new PageRequest(1L, 20L));

            String actual = capturedQuery.get();
            System.out.println();
            System.out.println("queryMapIndex recorded by the contract : " + metadata.queryMapIndex());
            System.out.println("Query string that reached the server   : " + actual);
            System.out.println("Expected (both maps merged)            : name=alice&status=1&current=1&size=20");
            System.out.println();

            boolean secondMapSent = actual != null && actual.contains("current=") && actual.contains("size=");
            if (secondMapSent) {
                System.out.println("RESULT: bug NOT reproduced - all query maps were sent. "
                        + "The upstream behaviour has changed; this repro is obsolete.");
                System.exit(2);
            }

            System.out.println("RESULT: REPRODUCED - the second @SpringQueryMap parameter was silently dropped.");
            System.out.println("        No warning, no exception: the caller sees a 200 and cannot tell.");
        }
        finally {
            server.stop(0);
        }
    }

}
