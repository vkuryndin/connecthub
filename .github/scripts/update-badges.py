"""Generate Shields.io endpoint JSON from a complete, successful Java test run."""

import argparse
import json
import re
import sys
import xml.etree.ElementTree as ET
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path


def validate_tests(directory: Path) -> int:
    files = sorted(directory.glob("TEST-*.xml"))
    if not files:
        raise ValueError(f"No JUnit XML reports in {directory}")
    total = 0
    for path in files:
        suite = ET.parse(path).getroot()
        if suite.tag != "testsuite":
            raise ValueError(f"Unexpected JUnit root in {path.name}: {suite.tag}")
        counts = {key: int(suite.attrib[key]) for key in ("tests", "skipped", "failures", "errors")}
        if any(value < 0 for value in counts.values()):
            raise ValueError(f"Invalid JUnit counts in {path.name}")
        if any(counts[key] for key in ("skipped", "failures", "errors")):
            raise ValueError(f"Incomplete or unsuccessful JUnit run: {path.name}: {counts}")
        total += counts["tests"]
    if total == 0:
        raise ValueError("No tests executed")
    return total


def coverage(report: ET.Element, kind: str) -> Decimal:
    # Root counters are totals for the entire report; nested counters would double count.
    counters = [item for item in report.findall("counter") if item.get("type") == kind]
    if len(counters) != 1:
        raise ValueError(f"Expected one root {kind} counter, found {len(counters)}")
    covered = int(counters[0].attrib["covered"])
    missed = int(counters[0].attrib["missed"])
    if min(covered, missed) < 0 or covered + missed == 0:
        raise ValueError(f"Invalid {kind} coverage totals")
    return Decimal(100) * covered / (covered + missed)


def badge_color(percent: Decimal) -> str:
    for threshold, color in ((90, "brightgreen"), (80, "green"), (70, "yellowgreen"),
                             (60, "yellow"), (50, "orange")):
        if percent >= threshold:
            return color
    return "red"


def badge(label: str, message: str, color: str) -> dict:
    return {"schemaVersion": 1, "label": label, "message": message, "color": color}


def build_badges(report_path: Path, results: Path, version_path: Path) -> dict:
    tests = validate_tests(results)
    report = ET.parse(report_path).getroot()
    if report.tag != "report":
        raise ValueError("Expected a JaCoCo XML report")
    version = version_path.read_text(encoding="utf-8").strip()
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", version):
        raise ValueError(f"Invalid VERSION: {version!r}")
    badges = {"version.json": badge("version", version, "blue")}
    for kind, filename, label in (("LINE", "backend-lines.json", "backend lines"),
                                  ("BRANCH", "backend-branches.json", "backend branches")):
        percent = coverage(report, kind)
        rounded = percent.quantize(Decimal("0.1"), rounding=ROUND_HALF_UP)
        badges[filename] = badge(label, f"{rounded}%", badge_color(percent))
    print(f"Validated {tests} JUnit tests; coverage badges: "
          f"{badges['backend-lines.json']['message']} lines, "
          f"{badges['backend-branches.json']['message']} branches")
    return badges


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, default=Path("build/reports/jacoco/test/jacocoTestReport.xml"))
    parser.add_argument("--test-results", type=Path, default=Path("build/test-results/test"))
    parser.add_argument("--version", type=Path, default=Path("VERSION"))
    parser.add_argument("--output", type=Path, default=Path("build/reports/badges"))
    args = parser.parse_args()
    try:
        badges = build_badges(args.report, args.test_results, args.version)
        args.output.mkdir(parents=True, exist_ok=True)
        for filename, payload in badges.items():
            (args.output / filename).write_text(json.dumps(payload, ensure_ascii=False) + "\n", encoding="utf-8")
    except (OSError, ET.ParseError, KeyError, ValueError) as exc:
        print(f"Badge generation failed: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
