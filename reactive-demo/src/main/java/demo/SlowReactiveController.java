package demo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.Map;

@RestController
public class SlowReactiveController {

    @GetMapping("/slow")
    Mono<Map<String, Object>> slow() {
        return Mono.delay(Duration.ofMillis(300))
                .map(tick -> Map.of("ok", true, "thread", Thread.currentThread().getName()));
    }

    @GetMapping("/blocking")
    Mono<Map<String, Object>> blocking() throws InterruptedException {
        Thread.sleep(300);
        return Mono.just(Map.of("ok", true, "thread", Thread.currentThread().getName()));
    }

    @GetMapping("/blocking-fixed")
    Mono<Map<String, Object>> blockingFixed() {
        return Mono.fromCallable(() -> {
            Thread.sleep(300);
            Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("ok", true);
            body.put("thread", Thread.currentThread().getName());
            return body;
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
