"""
Builds the app's offline Quran and adhkar assets.

Sources (npm packages, unpacked):
  quran-json 3.1.2        Uthmani text from QuranEnc (CC BY 4.0)
  quran-meta 7.1.0        Hafs page boundaries of the Madani mushaf (MIT)
  @kazishariar/hisnul-muslim-data 1.0.3   Hisn al-Muslim texts (CC BY 4.0)

Usage:
  npm pack quran-json@3.1.2 quran-meta@7.1.0 @kazishariar/hisnul-muslim-data@1.0.3
  (unpack each .tgz into its own folder)
  python3 tools/build_assets.py QURAN_JSON_DIR QURAN_META_DIR HISN_DIR app/src/main/assets
"""
import json
import os
import re
import sys


def load_page_list(meta_dir):
    dist = os.path.join(meta_dir, "package", "dist")
    name = next(f for f in os.listdir(dist) if f.startswith("HafsLists"))
    src = open(os.path.join(dist, name), encoding="utf-8").read()
    block = src[src.index("PageList"):]
    block = block[block.index("[") + 1:block.index("]")]
    nums = [int(x) for x in re.findall(r"\d+", block)]
    # nums[p] = absolute ayah number where page p starts; nums[605] = 6237 sentinel.
    assert nums[1] == 1 and nums[2] == 8 and nums[-1] == 6237 and len(nums) == 606, (nums[:4], len(nums))
    return nums


def build_quran(quran_dir, meta_dir, out_dir):
    surahs = json.load(open(os.path.join(quran_dir, "package", "dist", "quran.json"), encoding="utf-8"))
    flat = []
    for s in surahs:
        for v in s["verses"]:
            flat.append([s["id"], v["id"], v["text"].strip()])
    assert len(flat) == 6236, len(flat)
    pages_idx = load_page_list(meta_dir)
    pages = []
    for p in range(1, 605):
        start, end = pages_idx[p], pages_idx[p + 1]
        pages.append(flat[start - 1:end - 1])
    out = {
        "source": "Uthmani text: QuranEnc via quran-json (CC BY 4.0); pages: quran-meta (Hafs, Madani 604)",
        "surahs": [s["name"] for s in surahs],
        "pages": pages,
    }
    path = os.path.join(out_dir, "quran_pages.json")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
    print("quran:", path, os.path.getsize(path) // 1024, "KB")


# ---------------- Adhkar ----------------

COUNT_TAIL = re.compile(r"\(\s*[^()]*?(مرة|مرات|ثلاثاً|ثلاثا|أربعاً|عشر|مائة|إذا أصبح|إذا أمسى)[^()]*\)\s*$")


def clean(text):
    text = text.strip()
    while True:
        new = COUNT_TAIL.sub("", text).strip()
        if new == text:
            break
        text = new
    text = text.replace("*", " ۝ ")
    text = re.sub(r"\s+", " ", text)
    text = re.sub(r"\s+([،,.])", r"\1", text)
    return text.strip(" .،")


def build_adhkar(hisn_dir, out_dir):
    data = json.load(open(os.path.join(hisn_dir, "package", "data.json"), encoding="utf-8"))["data"]
    by_id = {x["id"]: x for x in data}

    def t(n):
        return by_id["hisn_%d" % n]["arabic"]

    def item(text, count=1, note=""):
        return {"text": text, "count": count, "note": note}

    def before(text, marker):
        return text[:text.index(marker)].strip(" .،:")

    muawwidhat = clean(t(100))
    kursi_with_taawwudh = clean(t(99))
    kursi = clean(t(124))

    morning = [
        item(kursi_with_taawwudh, 1, "آية الكرسي"),
        item(muawwidhat, 3, "الإخلاص والمعوذتان"),
        item(before(t(101), "وإذا أمسي"), 1),
        item(before(t(102), "وإذا أمسي"), 1),
        item(clean(t(103)), 1, "سيد الاستغفار"),
        item(clean(t(104)), 4),
        item(clean(t(105)), 1),
        item(clean(t(106)), 3),
        item(clean(t(107)), 7),
        item(clean(t(108)), 1),
        item(clean(t(109)), 1),
        item(clean(t(110)), 3),
        item(clean(t(111)), 3),
        item(clean(t(112)), 1),
        item(clean(t(113)), 1),
        item(clean(t(114)), 1),
        item("سبحان الله وبحمده", 100),
        item(clean(t(116)), 10, "أو مرة واحدة عند الكسل"),
        item(clean(t(117)), 100, "مائة مرة إذا أصبح"),
        item(clean(t(118)), 3, "إذا أصبح"),
        item(clean(t(119)), 1, "إذا أصبح"),
        item("أستغفر الله وأتوب إليه", 100, "مائة مرة في اليوم"),
        item(clean(t(122)), 10),
    ]

    evening = [
        item(kursi_with_taawwudh, 1, "آية الكرسي"),
        item(muawwidhat, 3, "الإخلاص والمعوذتان"),
        item("أمسينا وأمسى الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير، "
             "ربِّ أسألك خير ما في هذه الليلة وخير ما بعدها، وأعوذ بك من شر ما في هذه الليلة وشر ما بعدها، "
             "ربِّ أعوذ بك من الكسل وسوء الكبر، ربِّ أعوذ بك من عذابٍ في النار وعذابٍ في القبر", 1),
        item("اللهم بك أمسينا، وبك أصبحنا، وبك نحيا، وبك نموت، وإليك المصير", 1),
        item(clean(t(103)), 1, "سيد الاستغفار"),
        item(clean(t(104)).replace("أصبحت", "أمسيت"), 4),
        item(clean(t(105)).replace("أصبح بي", "أمسى بي"), 1),
        item(clean(t(106)), 3),
        item(clean(t(107)), 7),
        item(clean(t(108)), 1),
        item(clean(t(109)), 1),
        item(clean(t(110)), 3),
        item(clean(t(111)), 3),
        item(clean(t(112)), 1),
        item("أمسينا وأمسى الملك لله رب العالمين، اللهم إني أسألك خير هذه الليلة: فتحها، ونصرها، ونورها، وبركتها، وهداها، "
             "وأعوذ بك من شر ما فيها وشر ما بعدها", 1),
        item(clean(t(114)).replace("أصبحنا", "أمسينا"), 1),
        item("سبحان الله وبحمده", 100),
        item(clean(t(116)), 10, "أو مرة واحدة عند الكسل"),
        item(clean(t(121)), 3, "إذا أمسى"),
        item(clean(t(122)), 10),
    ]

    after_prayer = [
        item("أستغفر الله", 3),
        item("اللهم أنت السلام، ومنك السلام، تباركت يا ذا الجلال والإكرام", 1),
        item(clean(t(89)), 1),
        item(clean(t(90)), 1),
        item("سبحان الله", 33),
        item("الحمد لله", 33),
        item("الله أكبر", 33),
        item("لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير", 1, "تمام المائة"),
        item(clean(before(t(92), "بعد كل صلاة")), 1, "بعد كل صلاة مرة، وبعد الفجر والمغرب ثلاث مرات"),
        item(clean(before(t(93), "عقب كل صلاة")), 1, "آية الكرسي عقب كل صلاة"),
        item(clean(before(t(94), "عشر مرات")), 10, "بعد صلاة المغرب والفجر"),
        item(clean(before(t(95), "بعد السلام")), 1, "بعد صلاة الفجر"),
    ]

    waking = [
        item(clean(t(19).replace("*", "")), 1),
        item(clean(t(20).replace("*", "")), 1),
        item("لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير، سبحان الله، والحمد لله، "
             "ولا إله إلا الله، والله أكبر، ولا حول ولا قوة إلا بالله العلي العظيم، اللهم اغفر لي", 1,
             "لمن استيقظ من الليل"),
        item(clean(t(22)), 1, "آخر سورة آل عمران عند القيام من الليل"),
    ]

    sleep_hands = t(123)
    sleep = [
        item(clean(sleep_hands[sleep_hands.index("بسم الله"):sleep_hands.index("ثم يمسح")]), 3,
             "يجمع كفيه وينفث فيهما ويقرأ، ثم يمسح بهما ما استطاع من جسده، يبدأ برأسه ووجهه وما أقبل من جسده"),
        item(kursi, 1, "آية الكرسي"),
        item(clean(t(125)), 1, "آخر آيتين من سورة البقرة"),
        item(clean(t(126)), 1),
        item(clean(t(127)), 1),
        item(clean(t(128)), 3),
        item(clean(t(129)), 1),
        item("سبحان الله", 33),
        item("الحمد لله", 33),
        item("الله أكبر", 34),
        item(clean(t(131)), 1),
        item(clean(t(132)), 1),
        item(clean(t(133)), 1),
        item("قراءة سورة السجدة وسورة الملك", 1, "كان النبي ﷺ لا ينام حتى يقرأهما"),
        item(clean(t(135)), 1),
    ]

    core_sections = {"المقدمة", "أذكار الصباح والمساء", "أذكار الاستيقاظ من النوم", "أذكار النوم",
                     "الأذكار بعد السلام من الصلاة"}
    misc = []
    for x in data:
        sec = x["section"].strip()
        if sec in core_sections:
            continue
        if not misc or misc[-1]["title"] != sec:
            misc.append({"title": sec, "items": []})
        text = x["arabic"].replace("*", " ۝ ")
        text = re.sub(r"\s+", " ", text).strip()
        misc[-1]["items"].append(item(text, 1))

    out = {
        "source": "حصن المسلم (سعيد بن وهف القحطاني) عبر hisnul-muslim-data (CC BY 4.0)",
        "core": [
            {"id": "morning", "title": "أذكار الصباح", "items": morning},
            {"id": "evening", "title": "أذكار المساء", "items": evening},
            {"id": "after_prayer", "title": "أذكار بعد الصلاة", "items": after_prayer},
            {"id": "sleep", "title": "أذكار النوم", "items": sleep},
            {"id": "waking", "title": "أذكار الاستيقاظ", "items": waking},
        ],
        "misc": misc,
    }
    path = os.path.join(out_dir, "adhkar.json")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
    print("adhkar:", path, os.path.getsize(path) // 1024, "KB,", len(misc), "misc sections")


if __name__ == "__main__":
    quran_dir, meta_dir, hisn_dir, out_dir = sys.argv[1:5]
    os.makedirs(out_dir, exist_ok=True)
    build_quran(quran_dir, meta_dir, out_dir)
    build_adhkar(hisn_dir, out_dir)
