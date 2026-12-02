"""Async load tester for any OpenAI-compatible server (vLLM, SGLang, ...).

Sends streaming /v1/completions requests with a fixed number in flight and
measures, per request:
  TTFT  time to first token (queueing + prefill)
  TPOT  time per output token after the first (decode speed)
  E2E   total request latency
and, for the whole run, request throughput and output tokens per second.

Usage:
  python -m bench.load_test --url http://localhost:8000 --model Qwen/Qwen2.5-1.5B-Instruct \
      --workload chat --concurrency 8 --num-prompts 64 --out results/run.json
"""

from __future__ import annotations

import argparse
import asyncio
import json
import statistics
import time
from dataclasses import asdict, dataclass, field

import httpx

from bench.prompts import WORKLOADS


@dataclass
class RequestResult:
    ok: bool
    ttft_s: float = 0.0
    e2e_s: float = 0.0
    output_tokens: int = 0
    itl_s: list[float] = field(default_factory=list)  # gaps between streamed chunks
    error: str = ""

    @property
    def tpot_s(self) -> float:
        if self.output_tokens <= 1:
            return 0.0
        return (self.e2e_s - self.ttft_s) / (self.output_tokens - 1)


def percentile(values: list[float], p: float) -> float:
    """Linear-interpolated percentile, p in [0, 100]."""
    if not values:
        return float("nan")
    s = sorted(values)
    k = (len(s) - 1) * p / 100
    lo, hi = int(k), min(int(k) + 1, len(s) - 1)
    return s[lo] + (s[hi] - s[lo]) * (k - lo)


async def one_request(
    client: httpx.AsyncClient,
    url: str,
    model: str,
    prompt: str,
    max_tokens: int,
    ignore_eos: bool,
) -> RequestResult:
    payload = {
        "model": model,
        "prompt": prompt,
        "max_tokens": max_tokens,
        "temperature": 0.0,
        "stream": True,
        "stream_options": {"include_usage": True},
        "ignore_eos": ignore_eos,  # vLLM extension, ignored by other servers
    }
    start = time.perf_counter()
    first = None
    last = start
    chunks = 0
    usage_tokens = None
    itl: list[float] = []
    try:
        async with client.stream("POST", f"{url}/v1/completions", json=payload) as resp:
            if resp.status_code != 200:
                body = (await resp.aread()).decode(errors="replace")[:200]
                return RequestResult(ok=False, error=f"HTTP {resp.status_code}: {body}")
            async for line in resp.aiter_lines():
                if not line.startswith("data:"):
                    continue
                data = line[len("data:"):].strip()
                if data == "[DONE]":
                    break
                msg = json.loads(data)
                if msg.get("usage"):
                    usage_tokens = msg["usage"].get("completion_tokens")
                choices = msg.get("choices") or []
                if not choices or not choices[0].get("text"):
                    continue
                now = time.perf_counter()
                if first is None:
                    first = now
                else:
                    itl.append(now - last)
                last = now
                chunks += 1
    except (httpx.HTTPError, json.JSONDecodeError) as e:
        return RequestResult(ok=False, error=f"{type(e).__name__}: {e}")

    end = time.perf_counter()
    if first is None:
        return RequestResult(ok=False, error="no tokens received")
    # With speculative decoding one chunk can hold several tokens, so prefer the
    # server's own token count over counting chunks.
    tokens = usage_tokens if usage_tokens is not None else chunks
    return RequestResult(
        ok=True, ttft_s=first - start, e2e_s=end - start, output_tokens=tokens, itl_s=itl
    )


async def run_load(
    url: str,
    model: str,
    prompts: list[str],
    max_tokens: int,
    ignore_eos: bool,
    concurrency: int,
    timeout_s: float = 600.0,
) -> tuple[list[RequestResult], float]:
    """Run all prompts with at most `concurrency` requests in flight."""
    sem = asyncio.Semaphore(concurrency)
    limits = httpx.Limits(max_connections=concurrency, max_keepalive_connections=concurrency)
    async with httpx.AsyncClient(timeout=timeout_s, limits=limits) as client:

        async def guarded(p: str) -> RequestResult:
            async with sem:
                return await one_request(client, url, model, p, max_tokens, ignore_eos)

        t0 = time.perf_counter()
        results = await asyncio.gather(*(guarded(p) for p in prompts))
        wall = time.perf_counter() - t0
    return list(results), wall


def summarize(results: list[RequestResult], wall_s: float) -> dict:
    ok = [r for r in results if r.ok]
    ttft = [r.ttft_s * 1000 for r in ok]
    tpot = [r.tpot_s * 1000 for r in ok if r.output_tokens > 1]
    e2e = [r.e2e_s * 1000 for r in ok]
    total_out = sum(r.output_tokens for r in ok)

    def stats(xs: list[float]) -> dict:
        return {
            "mean": statistics.fmean(xs) if xs else float("nan"),
            "p50": percentile(xs, 50),
            "p95": percentile(xs, 95),
            "p99": percentile(xs, 99),
        }

    return {
        "requests": len(results),
        "failed": len(results) - len(ok),
        "errors": sorted({r.error for r in results if not r.ok})[:5],
        "wall_s": wall_s,
        "request_throughput_rps": len(ok) / wall_s if wall_s else 0.0,
        "output_tokens_total": total_out,
        "output_throughput_tok_s": total_out / wall_s if wall_s else 0.0,
        "ttft_ms": stats(ttft),
        "tpot_ms": stats(tpot),
        "e2e_ms": stats(e2e),
    }


async def warmup(url: str, model: str, n: int = 2) -> None:
    prompts = WORKLOADS["chat"][0](n)
    await run_load(url, model, prompts, max_tokens=8, ignore_eos=True, concurrency=n)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--url", default="http://localhost:8000")
    ap.add_argument("--model", required=True)
    ap.add_argument("--workload", choices=sorted(WORKLOADS), default="chat")
    ap.add_argument("--concurrency", type=int, default=8)
    ap.add_argument("--num-prompts", type=int, default=64)
    ap.add_argument("--out", default="")
    args = ap.parse_args()

    build, max_tokens, ignore_eos = WORKLOADS[args.workload]
    prompts = build(args.num_prompts)
    asyncio.run(warmup(args.url, args.model))
    results, wall = asyncio.run(
        run_load(args.url, args.model, prompts, max_tokens, ignore_eos, args.concurrency)
    )
    summary = summarize(results, wall)
    summary.update(workload=args.workload, concurrency=args.concurrency)
    print(json.dumps(summary, indent=2))
    if args.out:
        with open(args.out, "w") as f:
            json.dump({"summary": summary, "requests": [asdict(r) for r in results]}, f, indent=2)


if __name__ == "__main__":
    main()
