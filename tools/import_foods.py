#!/usr/bin/env python3
"""Builds catalogue/foods.json from tools/foods.csv and the USDA FoodData Central files.

Download "SR Legacy" and "FNDDS" as CSV from https://fdc.nal.usda.gov/download-datasets, unzip both into one folder, and
run:

    python3 tools/import_foods.py <folder>

Every value and every weight comes from USDA. The list only says which USDA food is meant and which portions people use.
Add --review to see what was matched.
"""

import csv
import json
import re
import sys
from decimal import ROUND_HALF_UP, Decimal
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
CATALOGUE = TOOLS.parent / "catalogue" / "foods.json"

SOURCE = "USDA FoodData Central"
LICENCE = "CC0 1.0"

# The first number is the one in SR Legacy and the second the one in FNDDS. The factor turns it into what the app stores.
NUTRIENTS = {
    "kcalTenths": ("1008", "208", 10),
    "proteinMg": ("1003", "203", 1000),
    "carbsMg": ("1005", "205", 1000),
    "fatMg": ("1004", "204", 1000),
}
MILLILITRES = {"cup": Decimal("236.588"), "fl oz": Decimal("29.5735")}
UNCHANGED = {"dosa", "idli", "katori", "kiwi", "large", "medium", "naan", "paratha", "puri", "small"}
PLURALS = {"half": "halves", "leaf": "leaves"}
FORMS = {"raw": "RAW", "cooked": "COOKED", "sold": "AS_SOLD"}
DIETS = {"veg": "VEG", "egg": "EGG", "non-veg": "NON_VEG"}
SECTIONS = {"fresh": "VEGETABLES_AND_FRUIT", "chilled": "DAIRY_EGGS_AND_MEAT", "dry": "DRY_GOODS"}


def rows(path):
    with open(path, encoding="utf-8", newline="") as file:
        yield from csv.DictReader(file)


def whole(number):
    return int(number.quantize(Decimal(1), ROUND_HALF_UP))


class Usda:
    """The foods of both data sets that the list asks for."""

    def __init__(self, folder, wanted):
        self.names, self.values, self.portions = {}, {}, {}
        for path in sorted(folder.rglob("food.csv")):
            for row in rows(path):
                if row["fdc_id"] in wanted:
                    self.names[row["fdc_id"]] = row["description"]
            for row in rows(path.with_name("food_nutrient.csv")):
                if row["fdc_id"] in wanted:
                    self.values[row["fdc_id"], row["nutrient_id"]] = Decimal(row["amount"])
            for row in rows(path.with_name("food_portion.csv")):
                if row["fdc_id"] in wanted:
                    text = " ".join((row["portion_description"], row["modifier"])).strip()
                    amount = Decimal(row["amount"] or 1)
                    self.portions.setdefault(row["fdc_id"], []).append((text, Decimal(row["gram_weight"]) / amount))
        # A few packaged foods that are in neither of the two data sets.
        for row in rows(TOOLS / "usda_labels.csv"):
            self.names[row["fdc_id"]] = row["description"]
            for column, (number, _, _) in zip(("kcal", "protein", "carbs", "fat"), NUTRIENTS.values()):
                if row[column]:
                    self.values[row["fdc_id"], number] = Decimal(row[column])

    def nutrition(self, fdc_id):
        result = {}
        for name, (legacy, survey, factor) in NUTRIENTS.items():
            value = self.values.get((fdc_id, legacy), self.values.get((fdc_id, survey)))
            result[name] = None if value is None else whole(value * factor)
        grams = sum(result[name] or 0 for name in ("proteinMg", "carbsMg", "fatMg")) / 1000
        if min(value or 0 for value in result.values()) < 0 or grams > 105:
            raise ValueError(f"{self.names[fdc_id]} has values that cannot be true")
        return result

    def weight(self, fdc_id, words):
        """The portion that is called exactly like that, or else starts with the words, or else has them somewhere."""
        found = self.portions.get(fdc_id, [])
        escaped = re.escape(words)
        for pattern in (rf"(1 )?{escaped}( \d+)?$", rf"(1 )?{escaped}(?!\w)", rf".*\b{escaped}(?!\w)"):
            for text, grams in found:
                if re.match(pattern, text, re.IGNORECASE):
                    return text, grams
        raise ValueError(f"{self.names[fdc_id]} has no portion “{words}”, only {[text for text, _ in found]}")


def plural(name):
    """Hindi words and sizes stay the same: 2 katori, 2 medium."""
    if name in UNCHANGED:
        return name
    if name in PLURALS:
        return PLURALS[name]
    return name + ("es" if name.endswith(("s", "ch")) else "s")


def portions(usda, fdc_id, text):
    """Reads "medium = medium; katori @150 = cup", where 150 millilitres are taken from the weight of a cup."""
    result = []
    for item in filter(None, (part.strip() for part in text.split(";"))):
        label, words = (part.strip() for part in item.split("="))
        name, _, millilitres = (part.strip() for part in label.partition("@"))
        match, grams = usda.weight(fdc_id, words)
        if millilitres:
            measure = next(measure for measure in MILLILITRES if words.startswith(measure))
            grams = grams * Decimal(millilitres) / MILLILITRES[measure]
        result.append({"name": name, "plural": plural(name), "grams": whole(grams)})
        if "--review" in sys.argv:
            print(f"      1 {name}, 2 {plural(name)}: {result[-1]['grams']} g from “{match}”")
    return result


def sold_by(usda, row, variants):
    """Reads "piece", which is one usual portion, or "litre = cup". Everything else is sold by its weight."""
    unit, _, words = (part.strip() for part in row["sold_by"].partition("="))
    if not unit:
        return None
    bought = next(variant for variant in variants if variant["form"] != "COOKED")
    if unit == "piece":
        return {"unit": "PORTION", "grams": bought["portions"][0]["grams"]}
    if unit != "litre":
        raise ValueError(f"nothing is sold by the {unit}")
    _, grams = usda.weight(str(bought["usdaId"]), words)
    return {"unit": "LITRE", "grams": whole(grams * 1000 / MILLILITRES[words])}


def food(usda, row):
    if "--review" in sys.argv:
        print(f"{row['name']} ({row['detail']})")
    variants = []
    for column, form in FORMS.items():
        fdc_id = row[column]
        if not fdc_id:
            continue
        if fdc_id not in usda.names:
            raise ValueError(f"USDA has no food {fdc_id}")
        nutrition = usda.nutrition(fdc_id)
        if "--review" in sys.argv:
            print(f"   {form} {fdc_id} {usda.names[fdc_id]} {list(nutrition.values())}")
        variants.append(
            {
                "form": form,
                "usdaId": int(fdc_id),
                "usdaName": usda.names[fdc_id],
                **nutrition,
                "portions": portions(usda, fdc_id, row[f"{column}_portions"]),
            }
        )
    if not variants:
        raise ValueError("no values")
    sold = sold_by(usda, row, variants)
    return {
        "id": row["id"],
        "name": row["name"],
        "otherNames": [name.strip() for name in row["other_names"].split(",") if name.strip()],
        "detail": row["detail"] or None,
        "diet": DIETS[row["diet"]],
        "shopSection": SECTIONS[row["shop_section"]],
        **({"madeFrom": row["made_from"]} if row["made_from"] else {}),
        **({"soldBy": sold} if sold else {}),
        "variants": variants,
        "source": SOURCE,
        "licence": LICENCE,
        "reviewStatus": "checked" if row["checked_by"] else "draft",
        **({"checkedBy": row["checked_by"]} if row["checked_by"] else {}),
    }


def main():
    listed = list(rows(TOOLS / "foods.csv"))
    ids = [row["id"] for row in listed]
    if len(ids) != len(set(ids)):
        raise ValueError(f"Listed twice: {sorted({name for name in ids if ids.count(name) > 1})}")
    bought = {row["id"] for row in listed if not row["made_from"]}
    if unknown := {row["made_from"] for row in listed if row["made_from"]} - bought:
        raise ValueError(f"Nobody can buy {sorted(unknown)}")
    usda = Usda(Path(sys.argv[1]), {row[form] for row in listed for form in FORMS if row[form]})
    foods, problems = [], []
    for row in listed:
        try:
            foods.append(food(usda, row))
        except ValueError as problem:
            problems.append(f"{row['id']}: {problem}")
    if problems:
        sys.exit("\n".join(problems))
    CATALOGUE.write_text(json.dumps({"foods": foods}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"{len(foods)} foods written")


if __name__ == "__main__":
    main()
