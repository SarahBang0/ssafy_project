import time

import pytest

from prespec_rag.amounts import find_amounts

LIMIT_SECONDS = 1.0


def _elapsed_and_result(text):
    start = time.perf_counter()
    result = find_amounts(text)
    return time.perf_counter() - start, result


def test_콤마_숫자_묶음이_이어지고_원이_없어도_1초_안에_끝난다():
    text = "예산 " + "123,456 " * 4 + "x"

    elapsed, result = _elapsed_and_result(text)

    assert result == []
    assert elapsed < LIMIT_SECONDS


def test_숫자만_길게_이어지고_원이_없어도_1초_안에_끝난다():
    text = "예산 " + "1" * 24 + " x"

    elapsed, result = _elapsed_and_result(text)

    assert result == []
    assert elapsed < LIMIT_SECONDS


def test_청크_크기_길이의_숫자_줄에_원이_없어도_1초_안에_끝난다():
    text = "예산 " + "123,456 " * 125 + "x"

    elapsed, result = _elapsed_and_result(text)

    assert result == []
    assert elapsed < LIMIT_SECONDS


@pytest.mark.parametrize("text, expected", [
    ("사업비 금198,093천원", [198_093_000]),
    ("예산 1억 9,809만 원", [198_090_000]),
    ("추정가격 198,093,000원", [198_093_000]),
    ("사업비 2.5억원", [250_000_000]),
    ("사업비 5천만원", [50_000_000]),
    ("사업비 3백만 원", [3_000_000]),
    ("용역비 1억원, 소요예산 2억 원", [100_000_000, 200_000_000]),
])
def test_금액_표현은_원_단위로_바뀐다(text, expected):
    assert [won for _, won in find_amounts(text)] == expected


@pytest.mark.parametrize("text", ["벌금 5,000원", "사업비 원"])
def test_라벨이_없거나_금액이_비어_있으면_금액으로_보지_않는다(text):
    assert find_amounts(text) == []


def test_백만_원_미만_금액은_사업_금액으로_보지_않는다():
    assert find_amounts("사업비 50만원") == []
