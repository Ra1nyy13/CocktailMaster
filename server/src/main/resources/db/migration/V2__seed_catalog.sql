INSERT INTO ingredient_categories (code, display_name)
VALUES
    ('BASE', 'Основа'),
    ('FRUIT', 'Фрукты'),
    ('HERB', 'Травы');

INSERT INTO ingredient_actions (code, display_name)
VALUES
    ('ADD', 'Добавить ингредиент'),
    ('MUDDLE', 'Размять'),
    ('SQUEEZE', 'Выжать сок'),
    ('SLICE', 'Нарезать');

INSERT INTO ingredients (id, name, category_code)
VALUES
    ('06dfb410-3bd3-4c57-bac1-992a934dda68', 'Вода', 'BASE'),
    ('c456647a-1398-4236-97a8-57729a3ea065', 'Лайм', 'FRUIT'),
    ('b16408e9-58db-47a7-bf0a-23aea7a95144', 'Мята', 'HERB');

INSERT INTO ingredient_allowed_actions (ingredient_id, action_code)
VALUES
    ('06dfb410-3bd3-4c57-bac1-992a934dda68', 'ADD'),
    ('c456647a-1398-4236-97a8-57729a3ea065', 'ADD'),
    ('c456647a-1398-4236-97a8-57729a3ea065', 'SQUEEZE'),
    ('c456647a-1398-4236-97a8-57729a3ea065', 'SLICE'),
    ('b16408e9-58db-47a7-bf0a-23aea7a95144', 'ADD'),
    ('b16408e9-58db-47a7-bf0a-23aea7a95144', 'MUDDLE');
