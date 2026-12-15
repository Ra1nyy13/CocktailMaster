"""Генерирует неизменяемые метаданные Presentation из утверждённого экспорта Figma."""

from pathlib import Path
import json
import textwrap

SOURCE = Path(__file__).with_name("geometry.json")
TARGET = SOURCE.parents[3] / (
    "android/app/src/main/kotlin/io/github/ra1nyy13/cocktailmaster/"
    "presentation/preparation/visual/PreparationAssetGeometry.kt"
)


def numbers(values):
    return ", ".join(f"{value}f" for value in values)


lines = [
    "package io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual",
    "",
    "/** Опоры и маски из утверждённого экспорта Figma. Источник — docs/design/preparation/geometry.json. */",
    "internal object PreparationAssetGeometry {",
]
for slug, asset in json.loads(SOURCE.read_text())["assets"].items():
    first, *rest = slug.split("_")
    name = first + "".join(part.title() for part in rest)
    width, height = asset["viewBox"][2:]
    lines.extend([
        f"    val {name} =",
        "        AssetGeometry(",
        f"            {width}f,",
        f"            {height}f,",
        f"            SceneBounds({numbers(asset['artBounds']['xyxy'])}),",
        "            mapOf(",
    ])
    for key, anchor in asset["anchors"].items():
        lines.append(f'                "{key}" to ScenePoint({numbers(anchor["viewBoxXY"])}),')
    lines.append("            ),")
    if asset["masks"]:
        lines.append("            mapOf(")
    for key, mask in asset["masks"].items():
        chunks = textwrap.wrap(mask["path"], 83, break_long_words=False, break_on_hyphens=False)
        if len(chunks) == 1 and len(key) + len(chunks[0]) <= 92:
            lines.append(f'                "{key}" to "{chunks[0]}",')
        else:
            lines.append(f'                "{key}" to')
            for index, chunk in enumerate(chunks):
                end = '",' if index == len(chunks) - 1 else ' " +'
                lines.append(f'                    "{chunk}{end}')
    if asset["masks"]:
        lines.append("            ),")
    lines.extend(["        )", ""])
lines.pop()
TARGET.write_text("\n".join(lines + ["}", ""]))
