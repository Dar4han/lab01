"""Closed-loop load generator for lab 13.

Same two numbers as oha: total requests, then concurrency.
Example: python scripts/lab13_load.py http://localhost:8085/api/slow 2000 200
"""

import sys
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor


def one(url):
    started = time.perf_counter()
    try:
        with urllib.request.urlopen(url, timeout=60) as response:
            response.read()
            code = response.status
    except urllib.error.HTTPError as error:
        return None, error.code
    except Exception:
        return None, 0
    return (time.perf_counter() - started) * 1000.0, code


def run(url, total, concurrency):
    started = time.perf_counter()
    latencies = []
    errors = 0
    with ThreadPoolExecutor(max_workers=concurrency) as pool:
        futures = [pool.submit(one, url) for _ in range(total)]
        for future in futures:
            latency, code = future.result()
            if latency is None or code != 200:
                errors += 1
            else:
                latencies.append(latency)
    elapsed = time.perf_counter() - started
    latencies.sort()

    def percentile(rank):
        if not latencies:
            return float("nan")
        index = min(len(latencies) - 1, round((rank / 100) * (len(latencies) - 1)))
        return latencies[index]

    ok = len(latencies)
    rps = ok / elapsed if elapsed else 0
    print(
        f"n={total} c={concurrency} rps={rps:.1f} "
        f"p50={percentile(50):.1f} p99={percentile(99):.1f} "
        f"errors={errors} elapsed={elapsed:.2f}s url={url}",
        flush=True,
    )


if __name__ == "__main__":
    run(sys.argv[1], int(sys.argv[2]), int(sys.argv[3]))
