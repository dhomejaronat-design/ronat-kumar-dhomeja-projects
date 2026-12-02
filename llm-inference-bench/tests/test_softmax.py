import pytest
import torch

from kernels.softmax import causal_mask, eager_softmax, fused_softmax


@pytest.mark.parametrize("shape", [(1, 2, 4, 4), (2, 3, 5, 7), (1, 1, 3, 130), (2, 2, 16, 16)])
@pytest.mark.parametrize("causal", [True, False])
def test_matches_eager(shape, causal):
    torch.manual_seed(0)
    x = torch.randn(*shape)
    out = fused_softmax(x, scale=0.125, causal=causal)
    ref = eager_softmax(x, scale=0.125, causal=causal)
    assert out.shape == x.shape
    torch.testing.assert_close(out, ref, atol=1e-6, rtol=1e-5)


def test_rows_sum_to_one_and_mask_is_zero():
    x = torch.randn(2, 2, 6, 9)
    out = fused_softmax(x, scale=1.0, causal=True)
    torch.testing.assert_close(out.sum(-1), torch.ones(2, 2, 6))
    assert (out[..., causal_mask(6, 9, "cpu")] == 0).all()


def test_large_values_stay_finite():
    # Without subtracting the row max, exp(1000) overflows to inf.
    x = torch.full((1, 1, 4, 4), 1000.0)
    out = fused_softmax(x, causal=False)
    assert torch.isfinite(out).all()
    torch.testing.assert_close(out, torch.full_like(x, 0.25))


def test_non_contiguous_input():
    x = torch.randn(2, 8, 4, 3).transpose(-1, -2)  # [2, 8, 3, 4], last dim not contiguous
    torch.testing.assert_close(fused_softmax(x, causal=False), eager_softmax(x, causal=False))


def test_rejects_short_keys_when_causal():
    with pytest.raises(ValueError):
        fused_softmax(torch.randn(1, 1, 5, 3), causal=True)
