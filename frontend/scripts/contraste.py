#!/usr/bin/env python3
"""Confere o contraste (WCAG AA, >= 4,5:1) das cores de tipo e de estado do src/styles/_tokens.scss.

Cada cor é testada sobre branco, sobre --bg, sobre --superficie-2 e sobre o próprio tom claro que tags, badges e
chips usam (color-mix com 18% da cor e 82% de branco). Uso: python3 scripts/contraste.py  (sai com 1 se falhar).
"""
import re
import sys
from pathlib import Path

TOKENS = Path(__file__).resolve().parent.parent / "src" / "styles" / "_tokens.scss"
MINIMO = 4.5


def rgb(hexa):
    hexa = hexa.lstrip("#")
    return tuple(int(hexa[i:i + 2], 16) for i in (0, 2, 4))


def luminancia(cor):
    def canal(c):
        c /= 255
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = (canal(c) for c in cor)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contraste(a, b):
    la, lb = sorted((luminancia(a), luminancia(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def misturar(cor, fracao):
    return tuple(round(c * fracao + 255 * (1 - fracao)) for c in cor)


def main():
    texto = TOKENS.read_text(encoding="utf-8")
    variaveis = dict(re.findall(r"--([a-z0-9-]+):\s*(#[0-9a-fA-F]{6})", texto))
    fundos = {"branco": (255, 255, 255), "--bg": rgb(variaveis["bg"]), "--superficie-2": rgb(variaveis["superficie-2"])}
    alvos = {k: v for k, v in variaveis.items() if k.startswith("t-") or k in ("ok", "perigo", "alerta", "tinta-2", "tinta-3")}
    falhou = False
    print(f"{'cor':16} {'branco':>7} {'--bg':>7} {'sup-2':>7} {'tom 18%':>8}")
    for nome, valor in alvos.items():
        cor = rgb(valor)
        medidas = [contraste(cor, f) for f in fundos.values()] + [contraste(cor, misturar(cor, 0.18))]
        ok = all(m >= MINIMO for m in medidas)
        falhou |= not ok
        print(f"--{nome:14} " + " ".join(f"{m:7.2f}" for m in medidas) + ("" if ok else "   <-- abaixo de 4,5"))
    sys.exit(1 if falhou else 0)


if __name__ == "__main__":
    main()
