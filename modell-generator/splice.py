"""Ersetzt Funktionen in models.py durch die Fassungen aus models_neu.py."""
import re

src = open("models.py").read()
import sys
neu = open(sys.argv[1] if len(sys.argv) > 1 else "models_neu.py").read()

# neue Materialien einmalig ergaenzen
if 'mat("skala_breit"' not in src:
    src = src.replace('mat("radio_auge", "led_gruen", None, glow=True)', '''mat("radio_auge", "led_gruen", None, glow=True)
mat("skala_breit", "skala_breit", None, glow=True)
mat("messing", "messing", 0.2, shine=0.85)
mat("stoff_fein", "stoff_fein", 0.12, shine=0.05)
mat("horn", "kunststoff_schwarz", 0.5, shine=0.45)''')

blocks = re.split(r"\n(?=def )", neu)
for b in blocks:
    m = re.match(r"def (\w+)\(", b.strip())
    if not m:
        continue
    name = m.group(1)
    body = b.strip("\n") + "\n"
    i = src.find("def " + name + "(")
    if i < 0:
        # neue Hilfsfunktion vor pa_anlage einfuegen
        k = src.index("def pa_anlage(")
        src = src[:k] + body + "\n\n" + src[k:]
        continue
    ends = [x for x in (src.find("\n# ------", i), src.find("\nMODELS", i), src.find("\ndef ", i + 5)) if x > 0]
    j = min(ends)
    src = src[:i] + body + "\n" + src[j:]
open("models.py", "w").write(src)
print("ersetzt:", [re.match(r"def (\w+)", b.strip()).group(1) for b in blocks if re.match(r"def (\w+)", b.strip())])
