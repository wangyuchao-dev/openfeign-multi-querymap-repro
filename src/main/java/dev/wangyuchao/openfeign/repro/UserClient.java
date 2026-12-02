package dev.wangyuchao.openfeign.repro;

import org.springframework.cloud.openfeign.SpringQueryMap;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The only thing that matters here: two parameters on one method are annotated with
 * {@code @SpringQueryMap}.
 */
public interface UserClient {

    @GetMapping("/users")
    String list(@SpringQueryMap UserQuery query, @SpringQueryMap PageRequest page);

}
