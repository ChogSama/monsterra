"""Smoke-test the generated MONSTERRA slide deck.

Run after tools/slides/build_monsterra_deck.py:

    python tools/slides/verify_deck.py
"""

from __future__ import annotations

import sys
from pathlib import Path

from pptx import Presentation
from pptx.util import Emu

ROOT = Path(__file__).resolve().parents[2]
DECK = ROOT / "docs" / "slide" / "MONSTERRA_Nhom1_BaoCaoCuoiKy.pptx"
PDF = ROOT / "docs" / "slide" / "MONSTERRA_Nhom1_BaoCaoCuoiKy.pdf"

REQUIRED = {
    "topic": ["MONSTERRA", "Game nhập vai chiến thuật"],
    "team": ["Lưu Ngọc Dũng", "Nguyễn Đăng Cường", "Nguyễn Công Dương",
             "Đỗ Đức Anh", "Đinh Đức Anh"],
    "tasks": ["NHIỆM VỤ", "A01", "E01–E07"],
    "results": ["KẾT QUẢ", "207", "70 loài"],
    "oop": ["Đóng gói", "Trừu tượng", "Kế thừa", "Đa hình", "SOLID", "Strategy"],
}


def text_of(slide) -> str:
    chunks = []
    for shape in slide.shapes:
        if shape.has_text_frame:
            chunks.append(shape.text_frame.text)
        if shape.has_table:
            for row in shape.table.rows:
                for cell in row.cells:
                    chunks.append(cell.text)
    return "\n".join(chunks)


def main() -> int:
    assert DECK.exists(), f"Missing deck: {DECK}"
    assert PDF.exists(), f"Missing PDF: {PDF}"
    assert DECK.stat().st_size > 100_000, "Deck looks empty"
    assert PDF.stat().st_size > 100_000, "PDF looks empty"

    prs = Presentation(DECK)
    assert len(prs.slides) == 8, f"Expected 8 slides, got {len(prs.slides)}"
    assert prs.slide_width == Emu(12192000), "Deck is not 16:9"
    assert prs.slide_height == Emu(6858000), "Deck is not 16:9"

    all_text = []
    for index, slide in enumerate(prs.slides, start=1):
        content = text_of(slide)
        all_text.append(content)
        assert content.strip(), f"Slide {index} has no text"
        notes = slide.notes_slide.notes_text_frame.text.strip()
        assert notes, f"Slide {index} has no speaker notes"
        for shape in slide.shapes:
            if shape.left is None:
                continue
            assert shape.left >= 0 and shape.top >= 0, f"Slide {index}: negative position"
            assert shape.left + shape.width <= prs.slide_width + Emu(10_000), \
                f"Slide {index}: shape overflows right ({shape.name})"
            assert shape.top + shape.height <= prs.slide_height + Emu(10_000), \
                f"Slide {index}: shape overflows bottom ({shape.name})"

    corpus = "\n".join(all_text).lower()
    for label, needles in REQUIRED.items():
        missing = [needle for needle in needles if needle.lower() not in corpus]
        assert not missing, f"{label}: missing {missing}"
    assert "template" not in corpus, "Template wording leaked into the deck"

    print(f"OK  slides={len(prs.slides)}  pptx={DECK.stat().st_size:,} bytes  "
          f"pdf={PDF.stat().st_size:,} bytes")
    print("OK  topic/team/tasks/results/OOP content present, notes present, no overflow")
    return 0


if __name__ == "__main__":
    sys.exit(main())
