# Lab 13 evidence

Variant 1. Cached read: `BookService.byId`, Caffeine. Async task: loan-confirmation mail. Scheduled job: overdue report, `fixedDelay` 30 seconds. Load test: 300 ms sleep, Tomcat pool of 20, concurrency 200.

Spring Boot 3.4.11, Java 25.0.4.1, Windows, 8 logical processors. `oha`, `hey` and `ab` are not installed, so every row below comes from the same closed-loop client, `scripts/lab13_load.py`, with the lab's two numbers: 2000 requests and concurrency 200. A warm-up of 500 requests at concurrency 50 was discarded before each row. Percentiles are nearest-rank.

Port 8080 is already taken on this machine by `AgentService.exe`, so the catalogue was measured on port 8085 with the same pool of 20 (`--server.port=8085`). The profile files still set 8080 for a machine where that port is free. `reactive-demo` ran on 8081 and logged `Netty started on port 8081`.

## Ceiling, computed before the platform-thread run

Little's law for a saturated pool: throughput = threads / service time.

20 / 0.300 s = **66.7 requests/s**.

That is the ceiling for `/api/slow` while the request threads are platform threads and the pool is 20. It says nothing about latency. With 200 requests in flight, the same law gives the residence time: 200 / 66.7 ≈ 3.0 s.

## Results

| Configuration | Concurrency | req/s | p50, ms | p99, ms | Errors |
|---|---:|---:|---:|---:|---:|
| MVC, platform threads (pool of 20) | 200 | 66.0 | 3025 | 3052 | 0 |
| MVC, virtual threads | 200 | 599.2 | 307 | 328 | 0 |
| WebFlux, Mono.delay | 200 | 607.7 | 304 | 320 | 0 |
| WebFlux, Thread.sleep on the event loop | 200 | 26.4 | 7533 | 7558 | 0 |
| WebFlux, sleep on boundedElastic | 200 | 236.3 | 602 | 1807 | 0 |

One response from each configuration:

- platform: `Thread[#52,http-nio-8085-exec-8,5,main]`
- virtual: `VirtualThread[#55,tomcat-handler-0]/runnable@ForkJoinPool-1-worker-1`
- Mono.delay: `parallel-1` (Reactor's parallel scheduler; the process is still Netty)
- event-loop sleep: `reactor-http-nio-3`
- boundedElastic: `boundedElastic-1`

## What the numbers say

The platform run landed on the ceiling: 66.0 against 66.7. All 20 Tomcat workers were occupied by the 300 ms sleep, so another 180 connections waited. Residence time 200 / 66.0 = 3.03 s, and p50 was 3025 ms. The pool, not the sleep, is what the client felt.

Virtual threads take the pool of 20 out of the way. `Thread.sleep` unmounts the carrier, so 200 requests really do wait at once. The new ceiling is the client's own concurrency: 200 / 0.300 = 667 requests/s. The run reached 599, about 90 percent of that, and p50 stayed at 307 ms. The missing 10 percent is the Python client and the scheduler, not a server queue. If `/api/slow` queried PostgreSQL, the ceiling would move again, to the connection pool: a virtual thread pinned or waiting on a JDBC connection does not create a 201st database session.

`Mono.delay` never holds a thread for the 300 ms, so it meets the same client ceiling, 608 requests/s, with p50 304 ms. The callback ran on `parallel-1`, which only shows that the timer fired on Reactor's parallel scheduler. The accept loop is Netty, from the startup log.

`Thread.sleep` inside the controller runs on a Netty event-loop thread. This machine has 8 processors, and Reactor Netty keeps one loop thread per processor, so the ceiling is 8 / 0.300 = 26.7 requests/s. The run produced 26.4. At concurrency 200 the predicted wait is 200 / 26.4 = 7.6 s, and p50 was 7533 ms. Eight threads, each stuck for 300 ms, are the whole collapse.

`boundedElastic` is a pool too. Its default cap is 10 times the processor count, here 80. The ceiling is 80 / 0.300 = 267 requests/s, and the run produced 236. That is why the fix recovers only part of `Mono.delay`: 120 of the 200 in-flight sleeps still queue for a worker. At concurrency 50, which is under the cap, the same endpoint did 161 requests/s, close to 50 / 0.300 = 167, so the pool was not the limit until the client outgrew it. p99 of 1807 ms is that queue.

For this catalogue I would keep Spring MVC and turn on virtual threads. The reads are short JDBC calls, and the cache already removes the repeated ones. WebFlux would force every JDBC call onto `boundedElastic`, which this table shows is just a smaller pool, while the security filter chain, Thymeleaf pages and transactions are already written for MVC.

## Cache, async, schedule (checked on the same run)

Second `GET /api/books/1` logged the basic-auth queries and no `select` from `books`. After `PUT /api/books/1` the next `GET` logged the book `select` again. `GET /actuator/caches` shows the Caffeine cache named `books`.

`POST /api/loans/7/confirm` returned in 14 ms. The controller logged `http-nio-8085-exec-6` and the mail method logged `async-1`. `POST /api/loans/7/confirm-direct` calls `loanConfirmed` from the same class, so the proxy is skipped: both lines were `http-nio-8085-exec-7` and the response took 2012 ms.

The overdue job logged `1 overdue loans (thread sched-1)` at startup and again every 30 seconds.
