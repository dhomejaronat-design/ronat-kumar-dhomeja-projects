"""Fused scale + causal mask + softmax kernel in Triton.

Inside attention, the scores S = QK^T go through three steps before they are
multiplied by V:

    P = softmax(mask(S * scale))

In PyTorch eager mode that is three separate kernels. Each one reads the whole
[batch, heads, q_len, k_len] tensor from GPU memory and writes it back, so the
data makes three round trips through DRAM. This op does almost no math per
byte, so its speed is set by memory bandwidth, and fusing the three steps into
one kernel means one read and one write.

The kernel gives each row of the score matrix to one Triton program. The row
is loaded once into registers, scaled, masked, turned into a numerically
stable softmax (subtract the row max before exp) in float32, and stored once.

Based on the fused softmax example in the official Triton tutorials, extended
with the scale and the causal mask that attention needs.
"""

from __future__ import annotations

import torch
import triton
import triton.language as tl


@triton.jit
def _scaled_masked_softmax_kernel(
    out_ptr,
    in_ptr,
    in_row_stride,
    out_row_stride,
    n_cols,
    q_len,
    scale,
    CAUSAL: tl.constexpr,
    BLOCK: tl.constexpr,
):
    row = tl.program_id(0)
    cols = tl.arange(0, BLOCK)
    in_bounds = cols < n_cols

    x = tl.load(in_ptr + row * in_row_stride + cols, mask=in_bounds, other=-float("inf"))
    x = x.to(tl.float32) * scale  # do the math in fp32 even for fp16 inputs

    if CAUSAL:
        # Rows are laid out as [batch*heads, q_len]; this row's query position:
        q_idx = row % q_len
        # Keys may be longer than queries (KV cache): query i sees keys <= i + offset.
        offset = n_cols - q_len
        x = tl.where(cols <= q_idx + offset, x, -float("inf"))

    x = x - tl.max(x, axis=0)
    num = tl.exp(x)
    y = num / tl.sum(num, axis=0)
    tl.store(out_ptr + row * out_row_stride + cols, y.to(out_ptr.dtype.element_ty), mask=in_bounds)


def fused_softmax(scores: torch.Tensor, scale: float = 1.0, causal: bool = True) -> torch.Tensor:
    """scores: [..., q_len, k_len] with k_len >= q_len. Returns the same shape and dtype."""
    q_len, k_len = scores.shape[-2], scores.shape[-1]
    if causal and k_len < q_len:
        raise ValueError("causal mask needs k_len >= q_len")
    x = scores.reshape(-1, k_len)
    if x.stride(-1) != 1:
        x = x.contiguous()
    out = torch.empty_like(x)
    block = triton.next_power_of_2(k_len)
    # More warps for long rows so each thread holds fewer elements.
    num_warps = 4 if block <= 2048 else (8 if block <= 4096 else 16)
    _scaled_masked_softmax_kernel[(x.shape[0],)](
        out, x, x.stride(0), out.stride(0), k_len, q_len, scale,
        CAUSAL=causal, BLOCK=block, num_warps=num_warps,
    )
    return out.reshape(scores.shape)


def causal_mask(q_len: int, k_len: int, device) -> torch.Tensor:
    """True where a query must NOT see the key."""
    q = torch.arange(q_len, device=device)[:, None]
    k = torch.arange(k_len, device=device)[None, :]
    return k > q + (k_len - q_len)


def eager_softmax(scores: torch.Tensor, scale: float = 1.0, causal: bool = True) -> torch.Tensor:
    """Unfused PyTorch reference: separate scale, mask and softmax kernels."""
    x = scores * scale
    if causal:
        x = x.masked_fill(causal_mask(x.shape[-2], x.shape[-1], x.device), float("-inf"))
    return torch.softmax(x.float(), dim=-1).to(scores.dtype)
