#!/usr/bin/env python3
"""Résumé lisible des tests et de la couverture dans la page de la CI (GitHub step summary).

Usage : ci_summary.py <dossier des résultats JUnit> [rapport JaCoCo XML]
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET


def junit(folder):
    total = failed = skipped = 0
    for path in glob.glob(os.path.join(folder, "**", "*.xml"), recursive=True):
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError:
            print(f"::warning::Résultat de test illisible : {path}")
            failed += 1
            total += 1
            continue
        suites = [root] if root.tag == "testsuite" else root.findall("testsuite")
        for s in suites:
            total += int(s.get("tests", 0))
            failed += int(s.get("failures", 0)) + int(s.get("errors", 0))
            skipped += int(s.get("skipped", 0))
    return total, failed, skipped


def coverage(path):
    root = ET.parse(path).getroot()
    for c in root.findall("counter"):
        if c.get("type") == "LINE":
            covered, missed = int(c.get("covered")), int(c.get("missed"))
            return 100.0 * covered / max(covered + missed, 1)
    return None


def main():
    total, failed, skipped = junit(sys.argv[1])
    lines = [f"### Tests : {total - failed - skipped} réussis, {failed} en échec, {skipped} ignorés"]
    if len(sys.argv) > 2 and os.path.exists(sys.argv[2]):
        pct = coverage(sys.argv[2])
        if pct is not None:
            lines.append(f"### Couverture des lignes : {pct:.1f} %")
    text = "\n".join(lines) + "\n"
    print(text)
    out = os.environ.get("GITHUB_STEP_SUMMARY")
    if out:
        with open(out, "a", encoding="utf-8") as f:
            f.write(text)
    if total == 0:
        print("::error::Aucun test n'a été exécuté")
        sys.exit(1)


if __name__ == "__main__":
    main()
