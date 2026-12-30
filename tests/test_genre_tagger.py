from app.services.genre_tagger import GENRE_KEYWORDS, match_genre_names, slugify


def test_match_genre_names_by_keywords() -> None:
    assert match_genre_names("Кино", "Группа крови (Rock Version)") == ["Рок"]
    assert match_genre_names("Some Track (Remix)") == ["Электроника"]
    assert match_genre_names("Lo-Fi Chill Beat") == ["Лоу-фай"]
    assert match_genre_names("Обычная песня", "Артист") == []
    assert match_genre_names("", "") == []


def test_every_genre_has_keywords() -> None:
    assert GENRE_KEYWORDS
    for name, keys in GENRE_KEYWORDS.items():
        assert name and keys


def test_slugify() -> None:
    assert slugify("Рэп и хип-хоп") == "rep-i-hip-hop"
    assert slugify("Rock & Roll") == "rock-roll"
    assert slugify("Поп") == "pop"
    assert len({slugify(name) for name in GENRE_KEYWORDS}) == len(GENRE_KEYWORDS)
