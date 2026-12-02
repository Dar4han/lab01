package kz.iitu.spring_lab_01.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class SlowController {

    @GetMapping("/api/slow")
    public Map<String, Object> slow() throws InterruptedException {
        Thread.sleep(300);
        return Map.of("ok", true, "thread", Thread.currentThread().toString());
    }
}
