from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from validate_translations import catalog, validate


class TranslationValidationTest(unittest.TestCase):
    def test_allows_numbered_reordering_and_literal_percent(self):
        validate({"size": "%s, %s (100%%)"}, {"size": "%2$s, %1$s (100%%)"}, "example")

    def test_catches_repeated_index_even_when_argument_count_matches(self):
        with self.assertRaisesRegex(ValueError, "format argument indexes differ"):
            validate({"size": "%1$s %2$s"}, {"size": "%1$s %1$s"}, "example")

    def test_reports_missing_and_extra_keys(self):
        with self.assertRaisesRegex(ValueError, "missing keys \\[old\\]; extra keys \\[new\\]"):
            validate({"old": "A"}, {"new": "B"}, "example")

    def test_rejects_duplicate_or_non_string_catalog_entries(self):
        with TemporaryDirectory() as temporary:
            path = Path(temporary, "lang.json")
            for content in ('{"key":"a","key":"b"}', '{"key":false}', '{"key":" "}'):
                with self.subTest(content=content), self.assertRaises(ValueError):
                    path.write_text(content, encoding="utf-8")
                    catalog(path)
