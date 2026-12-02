"""Run the load tester against a tiny fake OpenAI-compatible streaming server."""

import asyncio
import json
import socket
import threading
import time

import pytest
import uvicorn
from fastapi import FastAPI, Request
from fastapi.responses import PlainTextResponse, StreamingResponse

from bench.load_test import percentile, run_load, summarize
from bench.sweep import read_metrics

PREFILL_S = 0.05
TOKEN_S = 0.01

app = FastAPI()


@app.post("/v1/completions")
async def completions(req: Request):
    body = await req.json()
    n = body["max_tokens"]
    if body["prompt"] == "fail":
        return PlainTextResponse("boom", status_code=500)

    async def gen():
        await asyncio.sleep(PREFILL_S)
        for i in range(n):
            yield f"data: {json.dumps({'choices': [{'text': f't{i} '}]})}\n\n"
            await asyncio.sleep(TOKEN_S)
        usage = {"choices": [], "usage": {"completion_tokens": n}}
        yield f"data: {json.dumps(usage)}\n\n"
        yield "data: [DONE]\n\n"

    return StreamingResponse(gen(), media_type="text/event-stream")


@app.get("/metrics")
async def metrics():
    return PlainTextResponse(
        "# HELP x\n"
        'vllm:spec_decode_num_draft_tokens_total{model_name="m"} 40.0\n'
        'vllm:spec_decode_num_accepted_tokens_total{model_name="m"} 30.0\n'
        "vllm:other_metric 5\n"
    )


@pytest.fixture(scope="module")
def server():
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]
    srv = uvicorn.Server(uvicorn.Config(app, host="127.0.0.1", port=port, log_level="error"))
    t = threading.Thread(target=srv.run, daemon=True)
    t.start()
    while not srv.started:
        time.sleep(0.05)
    yield f"http://127.0.0.1:{port}"
    srv.should_exit = True
    t.join(timeout=5)


def test_measures_ttft_tpot_and_throughput(server):
    prompts = ["hello"] * 8
    results, wall = asyncio.run(run_load(server, "m", prompts, max_tokens=10, ignore_eos=True, concurrency=4))
    s = summarize(results, wall)
    assert s["failed"] == 0
    assert s["output_tokens_total"] == 80
    assert PREFILL_S * 1000 * 0.8 < s["ttft_ms"]["p50"] < 500
    assert TOKEN_S * 1000 * 0.8 < s["tpot_ms"]["p50"] < 100
    # 8 requests, 4 at a time -> about two "waves" of ~0.15 s each.
    assert 0.2 < wall < 2.0
    assert s["output_throughput_tok_s"] == pytest.approx(80 / wall)


def test_concurrency_limit_is_respected(server):
    prompts = ["hello"] * 6
    _, wall_serial = asyncio.run(run_load(server, "m", prompts, 5, True, concurrency=1))
    _, wall_parallel = asyncio.run(run_load(server, "m", prompts, 5, True, concurrency=6))
    assert wall_serial > 3 * wall_parallel


def test_failed_requests_are_reported(server):
    results, wall = asyncio.run(run_load(server, "m", ["fail", "ok"], 3, True, concurrency=2))
    s = summarize(results, wall)
    assert s["failed"] == 1
    assert "HTTP 500" in s["errors"][0]


def test_read_metrics_sums_labelled_counters(server):
    m = read_metrics(server)
    assert m["vllm:spec_decode_num_draft_tokens_total"] == 40.0
    assert m["vllm:spec_decode_num_accepted_tokens_total"] == 30.0
    assert "vllm:other_metric" not in m


def test_percentile():
    assert percentile([1, 2, 3, 4], 50) == 2.5
    assert percentile([5], 99) == 5
    assert percentile(list(range(101)), 95) == 95
