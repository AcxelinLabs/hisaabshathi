"""Fine-tunes the English Parakeet TDT-CTC 110M (CTC branch) on CPU, fast.

Same approach as train2.py for IndicConformer: freeze the lower conformer layers,
cache their output, train only the upper layers and CTC head. The checkpoint is
nvidia/parakeet-tdt_ctc-110m from Hugging Face (CC-BY-4.0, public, not gated).

usage: train_parakeet.py <ckpt_dir> <train.jsonl> <dev.jsonl> <out_dir> [epochs] [freeze] [lr]
"""
import json, math, os, random, sys, time
import numpy as np, soundfile as sf, torch
from pathlib import Path

ckpt_dir = Path(sys.argv[1])
train_p, dev_p, out = sys.argv[2], sys.argv[3], sys.argv[4]
epochs    = int(sys.argv[5])   if len(sys.argv) > 5 else 4
freeze    = int(sys.argv[6])   if len(sys.argv) > 6 else 8
peak_lr   = float(sys.argv[7]) if len(sys.argv) > 7 else 3e-5
BATCH_FRAMES = 2500
os.makedirs(out, exist_ok=True)
torch.set_num_threads(4); torch.manual_seed(0); random.seed(0)

# --- load model from .nemo or extracted checkpoint directory ----------------------
import nemo.collections.asr as nemo_asr

nemo_file = next(iter(ckpt_dir.glob("*.nemo")), None)
if nemo_file:
    m = nemo_asr.models.ASRModel.restore_from(str(nemo_file))
else:
    # Already extracted directory (model_config.yaml + model_weights.ckpt)
    cfg_path = ckpt_dir / "model_config.yaml"
    wt_path  = ckpt_dir / "model_weights.ckpt"
    if not cfg_path.exists() or not wt_path.exists():
        raise SystemExit(f"Need either a .nemo file or model_config.yaml + model_weights.ckpt in {ckpt_dir}")
    from omegaconf import OmegaConf
    cfg = OmegaConf.load(cfg_path)
    m = nemo_asr.models.ASRModel(cfg=cfg)
    m.load_state_dict(torch.load(str(wt_path), map_location="cpu"), strict=False)

m = m.eval()
enc = m.encoder

# CTC blank token index — ConvASRDecoder uses last token (num_classes - 1) as blank
blank = m.ctc_decoder.num_classes_with_blank - 1

def encode_text(text: str):
    """Tokenise text using the model's BPE tokeniser."""
    return m.tokenizer.text_to_ids(text)

def load_audio(rows):
    wavs = [sf.read(r["audio"], dtype="float32")[0] for r in rows]
    x = torch.zeros(len(rows), max(len(w) for w in wavs))
    for i, w in enumerate(wavs): x[i, :len(w)] = torch.from_numpy(w)
    return x, torch.tensor([len(w) for w in wavs])

# split path: frozen bottom + trainable top (identical to train2.py)
def bottom(feats, flens):
    x, L = enc.pre_encode(x=feats.transpose(1, 2), lengths=flens); L = L.to(torch.int64)
    x, pos = enc.pos_enc(x=x)
    pad, att = enc._create_masks(att_context_size=enc.att_context_size, padding_length=L,
                                 max_audio_length=x.size(1), offset=None, device=x.device)
    for layer in enc.layers[:freeze]:
        x = layer(x=x, att_mask=att, pos_emb=pos, pad_mask=pad)
    return x, L

def top(x, L):
    _, pos = enc.pos_enc(x=torch.zeros_like(x))
    pad, att = enc._create_masks(att_context_size=enc.att_context_size, padding_length=L,
                                 max_audio_length=x.size(1), offset=None, device=x.device)
    for layer in enc.layers[freeze:]:
        x = layer(x=x, att_mask=att, pos_emb=pos, pad_mask=pad)
    # Parakeet Hybrid model: CTC head is m.ctc_decoder (ConvASRDecoder)
    # _DECODER_TRANSPOSE is set by the probe in the verification block below
    if _DECODER_TRANSPOSE:
        logits = m.ctc_decoder.decoder_layers(x.transpose(1, 2)).transpose(1, 2)
    else:
        logits = m.ctc_decoder.decoder_layers(x)
    return logits.log_softmax(-1)

# --- verify split matches full model ----------------------------------------------
with torch.no_grad():
    r0 = [json.loads(open(train_p, encoding="utf-8").readline())]
    w, l = load_audio(r0); m.preprocessor.featurizer.dither = 0.0
    f, fl = m.preprocessor(input_signal=w, length=l)
    enc_out = m.encoder(audio_signal=f, length=fl)[0]  # shape: [B, T, D]
    # Probe decoder_layers to find the right input layout
    # Try [B, D, T] first (Conv1d standard), fall back to [B, T, D]
    B, T, D = enc_out.shape
    try:
        full_logits = m.ctc_decoder.decoder_layers(enc_out.transpose(1, 2)).transpose(1, 2).log_softmax(-1)
        _DECODER_TRANSPOSE = True  # noqa: used by top()
    except RuntimeError:
        full_logits = m.ctc_decoder.decoder_layers(enc_out).log_softmax(-1)
        _DECODER_TRANSPOSE = False
    print(f"decoder transpose mode: {_DECODER_TRANSPOSE}", flush=True)
    x, L = bottom(f, fl); split = top(x, L)
    diff = float((full_logits - split).abs().max())
    print(f"split-vs-full max diff {diff}", flush=True)
    assert diff < 1e-2, f"split mismatch: {diff}"

# --- cache frozen layers ----------------------------------------------------------
def load_rows(p):
    rows = []
    for line in open(p, encoding="utf-8"):
        r = json.loads(line)
        ids = encode_text(r["text"])
        if ids:
            r["ids"] = ids
            rows.append(r)
    return rows

train, dev = load_rows(train_p), load_rows(dev_p)
cache_p = f"{out}/cache_f{freeze}.pt"
if os.path.exists(cache_p):
    cache = torch.load(cache_p, weights_only=True)
else:
    cache = []; t0 = time.time()
    with torch.no_grad():
        for i in range(0, len(train), 8):
            b = train[i:i+8]; w, l = load_audio(b)
            f, fl = m.preprocessor(input_signal=w, length=l)
            x, L = bottom(f, fl)
            for j in range(len(b)): cache.append(x[j, :L[j]].to(torch.float16).clone())
            if i % 400 == 0: print(f"cached {i}/{len(train)} {(time.time()-t0)/60:.1f} min", flush=True)
    torch.save(cache, cache_p)
print(f"cache ready: {len(cache)} clips, {sum(c.shape[0] for c in cache)*0.04/3600:.2f} h", flush=True)

if not cache:
    raise SystemExit("no trainable samples after encoding — check audio files")

# --- train -----------------------------------------------------------------------
for p in m.parameters(): p.requires_grad = False
for layer in enc.layers[freeze:]:
    for p in layer.parameters(): p.requires_grad = True
for p in m.ctc_decoder.parameters(): p.requires_grad = True
trainable = [p for p in m.parameters() if p.requires_grad]
print(f"trainable {sum(p.numel() for p in trainable)//1_000_000} M params", flush=True)

def time_mask(x, L):
    for i in range(x.size(0)):
        n = int(L[i])
        for _ in range(5):
            w = random.randint(0, max(1, int(0.05*n))); s = random.randint(0, max(0, n-w))
            x[i, s:s+w] = 0
    return x

def batches():
    idx = sorted(range(len(train)), key=lambda i: cache[i].shape[0] + random.random()*20)
    out_, cur, mx = [], [], 0
    for i in idx:
        T = cache[i].shape[0]
        if cur and (len(cur)+1)*max(mx, T) > BATCH_FRAMES:
            out_.append(cur); cur, mx = [], 0
        cur.append(i); mx = max(mx, T)
    if cur: out_.append(cur)
    random.shuffle(out_); return out_

def evaluate(rows):
    from evalset import edits, norm
    m.eval(); we = wn = 0
    with torch.no_grad():
        for i in range(0, len(rows), 8):
            b = rows[i:i+8]; w, l = load_audio(b)
            f, fl = m.preprocessor(input_signal=w, length=l)
            x, L = bottom(f, fl); lp = top(x, L)
            for j, r in enumerate(b):
                ids = lp[j, :L[j]].argmax(-1).tolist()
                # CTC decode: collapse repeats and remove blank
                prev, out_ids = -1, []
                for id_ in ids:
                    if id_ != prev and id_ != blank: out_ids.append(id_)
                    prev = id_
                hyp = norm(m.tokenizer.ids_to_text(out_ids))
                ref = norm(r["text"])
                we += edits(hyp.split(), ref.split()); wn += len(ref.split())
    return we / max(wn, 1)

spe = len(batches()); total = spe * epochs; warm = max(20, total // 20)
opt = torch.optim.AdamW(trainable, lr=peak_lr, weight_decay=1e-3)
sched = torch.optim.lr_scheduler.LambdaLR(opt, lambda s: min(1.0, (s+1)/warm) * max(0.05, 0.5*(1+math.cos(math.pi*min(1.0, s/max(total,1))))))
ctc = torch.nn.CTCLoss(blank=blank, zero_infinity=True)
best = evaluate(dev); print(f"steps/epoch {spe}; dev WER before training {best:.4f}", flush=True)

# Save initial state
save_keys = lambda: {k: v for k, v in m.state_dict().items() if k.startswith(("encoder.", "decoder."))}
torch.save(save_keys(), f"{out}/best.pt")
log = open(f"{out}/log.jsonl", "a"); step = 0; t0 = time.time()

for ep in range(epochs):
    for b in batches():
        m.train()
        T = max(cache[i].shape[0] for i in b)
        x = torch.zeros(len(b), T, cache[0].shape[1])
        for j, i in enumerate(b): x[j, :cache[i].shape[0]] = cache[i].float()
        L = torch.tensor([cache[i].shape[0] for i in b])
        x = time_mask(x, L)
        lp = top(x, L)
        tg = torch.cat([torch.tensor(train[i]["ids"]) for i in b])
        tl = torch.tensor([len(train[i]["ids"]) for i in b])
        loss = ctc(lp.transpose(0, 1), tg, L, tl)
        opt.zero_grad(); loss.backward()
        torch.nn.utils.clip_grad_norm_(trainable, 1.0); opt.step(); sched.step(); step += 1
        if step % 10 == 0:
            print(f"ep {ep} step {step}/{total} loss {loss.item():.3f} lr {sched.get_last_lr()[0]:.2e} {(time.time()-t0)/60:.1f} min", flush=True)
        if step % max(1, spe // 2) == 0 or step == total:
            wer = evaluate(dev)
            rec = {"step": step, "epoch": ep, "dev_wer": round(wer, 4), "loss": round(loss.item(), 3), "min": round((time.time()-t0)/60, 1)}
            print("DEV", rec, flush=True); log.write(json.dumps(rec)+"\n"); log.flush()
            if wer < best:
                best = wer
                torch.save(save_keys(), f"{out}/best.pt")
                print(f"  saved best ({best:.4f})", flush=True)

print(f"done, best dev WER {round(best, 4)}", flush=True)
