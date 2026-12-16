# Ресурсы сцены приготовления

Утверждённая серия CocktailMaster в стиле Stylized 2D Game Asset. Исходные SVG и geometry.json взяты из экспорта Figma. [Редактируемые оригиналы и превью](https://www.figma.com/design/Apqo6xzIrXXLnYPGV7kjyq?node-id=4-553)

- Для джиггера используйте jigger_back → содержимое через Jigger_ContentMask → jigger_front.
- Для стакана используйте glass_back → содержимое через Glass_ContentMask → glass_front → glass_highlights.
- В Android группы Teaspoon_Back/Front и Bowl_Back/Front извлечены из исходных teaspoon.svg и preparation_bowl.svg. Размеры холста у всех слоёв предмета совпадают.
- Опоры заданы в координатах исходного viewBox и в нормализованном виде. Маски заданы контурами в координатах viewBox. Прозрачные поля сохранены.
- Дополнительный набор включает шейкер, семь моделей ингредиентов и две стойки. Корпус, крышка и колпачок совпадают по холсту 240 × 316. В `geometry.json` сохранены исходные опоры расширения, границы видимой графики и контур отверстия корпуса. Обе стойки используют одну геометрию рабочей поверхности. [Дополнительный набор в Figma](https://www.figma.com/design/Apqo6xzIrXXLnYPGV7kjyq?node-id=15-37)

Обновить Kotlin-метаданные после нового экспорта можно командой `python3 docs/design/preparation/generate_geometry.py` из корня проекта.

## Дополнение практики № 22

[Исходные SVG, геометрия льда, колы и Sprite, логотип и адаптивная иконка](practice22/README.md)
