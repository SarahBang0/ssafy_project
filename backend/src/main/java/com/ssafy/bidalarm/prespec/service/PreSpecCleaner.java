package com.ssafy.bidalarm.prespec.service;

import com.ssafy.bidalarm.global.client.G2bPreSpec;
import com.ssafy.bidalarm.global.parse.G2bValues;
import com.ssafy.bidalarm.prespec.domain.CleanedPreSpec;
import java.util.Map;

/** 받은 사전규격 한 건을 pre_spec 칼럼 값으로 정제한다 (FR-DATA-09.3). */
public class PreSpecCleaner {

  public CleanedPreSpec clean(G2bPreSpec preSpec) {
    Map<String, String> f = preSpec.fields();
    return new CleanedPreSpec(
        G2bValues.text(f.get("bfSpecRgstNo")),
        G2bValues.text(f.get("prdctClsfcNoNm")),
        G2bValues.text(f.get("orderInsttNm")),
        G2bValues.text(f.get("rlDminsttNm")),
        G2bValues.amount(f.get("asignBdgtAmt")),
        G2bValues.dateTime(f.get("opninRgstClseDt")),
        G2bValues.dateTime(f.get("rgstDt")),
        G2bValues.dateTime(f.get("chgDt")),
        G2bValues.text(f.get("bidNtceNoList")),
        G2bValues.text(f.get("specDocFileUrl1")),
        preSpec.rawJson());
  }
}
