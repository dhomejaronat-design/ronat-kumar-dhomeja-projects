"""Deterministic prompt sets, so every config is tested on exactly the same requests.

Two workloads:
  chat       Many users share one long system prompt and ask short questions.
             Good for showing prefix caching and batching.
  code_edit  The model must copy a code file back with a small change. Most of
             the output already appears in the prompt, which is the best case
             for n-gram (prompt lookup) speculative decoding.
"""

from __future__ import annotations

import random

SYSTEM_PROMPT = (
    "You are a support assistant for a cloud GPU provider. Follow these rules. "
    + " ".join(
        f"Rule {i}: answer clearly, cite the relevant product page, never share "
        f"customer data, and keep replies under 120 words."
        for i in range(1, 41)
    )
)

QUESTIONS = [
    "How do I resize a GPU instance without losing data?",
    "Why is my training job stuck at 0% GPU utilization?",
    "What is the difference between spot and on-demand GPUs?",
    "How do I mount a shared filesystem across nodes?",
    "My container cannot see the GPU. What should I check?",
    "How is storage billed when an instance is stopped?",
    "Can I run multi-node jobs with NCCL over Ethernet?",
    "How do I set a monthly budget alert?",
    "What CUDA versions are preinstalled on the base image?",
    "How do I move a volume to another region?",
    "Why did my instance get preempted?",
    "How do I enable MIG on an A100?",
]

_FUNCS = [
    ("parse_config", "path", "Read a YAML config file and return a dict."),
    ("retry_request", "url", "Call an HTTP endpoint with exponential backoff."),
    ("batch_items", "items", "Split a list into fixed size batches."),
    ("moving_average", "values", "Return the moving average of a list."),
    ("normalize_scores", "scores", "Scale scores to the range 0 to 1."),
    ("merge_intervals", "intervals", "Merge overlapping intervals."),
]


def _code_file(seed: int) -> str:
    rng = random.Random(seed)
    parts = ["import math", "import time", "", ""]
    for name, arg, doc in rng.sample(_FUNCS, k=len(_FUNCS)):
        parts += [
            f"def {name}({arg}, limit=100):",
            f'    """{doc}"""',
            "    result = []",
            f"    for i, item in enumerate({arg}):",
            "        if i >= limit:",
            "            break",
            "        result.append(item)",
            "    return result",
            "",
            "",
        ]
    return "\n".join(parts)


def chat_prompts(n: int) -> list[str]:
    return [
        f"{SYSTEM_PROMPT}\n\nUser: {QUESTIONS[i % len(QUESTIONS)]}\nAssistant:"
        for i in range(n)
    ]


def code_edit_prompts(n: int) -> list[str]:
    return [
        "Rename the parameter `limit` to `max_items` everywhere in this file. "
        "Return the full updated file and nothing else.\n\n"
        f"```python\n{_code_file(seed=i)}```\n\nUpdated file:\n```python\n"
        for i in range(n)
    ]


WORKLOADS = {
    # name: (prompt builder, max output tokens, ignore_eos)
    # ignore_eos=True forces a fixed output length so configs are compared fairly.
    "chat": (chat_prompts, 128, True),
    # code_edit stops at EOS so speculative decoding is judged on a real task.
    "code_edit": (code_edit_prompts, 512, False),
}
