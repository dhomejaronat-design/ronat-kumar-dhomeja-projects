from bench.prompts import SYSTEM_PROMPT, WORKLOADS, chat_prompts, code_edit_prompts


def test_prompts_are_deterministic():
    assert chat_prompts(5) == chat_prompts(5)
    assert code_edit_prompts(3) == code_edit_prompts(3)


def test_chat_prompts_share_a_long_prefix():
    ps = chat_prompts(4)
    assert all(p.startswith(SYSTEM_PROMPT) for p in ps)
    assert len(SYSTEM_PROMPT.split()) > 500  # long enough for prefix caching to matter


def test_workloads():
    assert set(WORKLOADS) == {"chat", "code_edit"}
    assert "limit" in code_edit_prompts(1)[0]
