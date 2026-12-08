package com.ssafy.bidalarm.bid.service;

import com.ssafy.bidalarm.bid.domain.BidLimits;
import com.ssafy.bidalarm.bid.domain.BidNotice;
import com.ssafy.bidalarm.bid.domain.BidStatus;
import com.ssafy.bidalarm.bid.domain.LicenseJudgement;
import com.ssafy.bidalarm.bid.domain.LimitState;
import com.ssafy.bidalarm.bid.domain.QualificationReason;
import com.ssafy.bidalarm.bid.domain.QualificationStatus;
import com.ssafy.bidalarm.bid.domain.RegionJudgement;
import com.ssafy.bidalarm.bid.dto.BidQualificationResponse;
import com.ssafy.bidalarm.bid.mapper.CollectLogMapper;
import com.ssafy.bidalarm.company.dto.CompanyProfile;
import com.ssafy.bidalarm.company.dto.License;
import com.ssafy.bidalarm.company.service.CompanyProfileService;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;

/** 공고 참가 자격 판정 서비스. FR-BID-06.4 */
@Service
public class BidQualificationService {

  private final CompanyProfileService profileService;
  private final BidNoticeFinder finder;
  private final BidLimitReader limitReader;
  private final CollectLogMapper collectLogMapper;
  private final RegionJudge regionJudge = new RegionJudge();
  private final LicenseJudge licenseJudge = new LicenseJudge();

  public BidQualificationService(
      CompanyProfileService profileService,
      BidNoticeFinder finder,
      BidLimitReader limitReader,
      CollectLogMapper collectLogMapper) {
    this.profileService = profileService;
    this.finder = finder;
    this.limitReader = limitReader;
    this.collectLogMapper = collectLogMapper;
  }

  public BidQualificationResponse getQualification(long memberId, String bidNo) {
    CompanyProfile profile = profileService.getProfile(memberId);
    BidNotice notice = finder.find(bidNo);
    BidLimits limits =
        limitReader.read(notice.getBidNo(), notice.getBidOrd(), notice.getRegisteredAt());

    RegionJudgement region = judgeRegion(limits, profile);
    LicenseJudgement license = judgeLicense(limits, profile);

    return new BidQualificationResponse(
        notice.getBidNo(),
        notice.getBidOrd(),
        notice.getStatus() == BidStatus.CANCELED,
        worse(region.status(), license.status()),
        new BidQualificationResponse.RegionPart(region.status(), region.limits(), region.reasons()),
        new BidQualificationResponse.LicensePart(
            license.status(), license.groups(), license.reasons()),
        collectLogMapper
            .findLastBidLimitSuccessEnd()
            .map(t -> t.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "+09:00")
            .orElse(null));
  }

  private RegionJudgement judgeRegion(BidLimits limits, CompanyProfile profile) {
    if (limits.regionState() == LimitState.LIMITED) {
      return regionJudge.judge(limits.regionNames(), profile.region());
    }
    return limits.regionState() == LimitState.NONE
        ? new RegionJudgement(QualificationStatus.MET, List.of(), List.of())
        : new RegionJudgement(QualificationStatus.UNKNOWN, List.of(), List.of(notCollected()));
  }

  private LicenseJudgement judgeLicense(BidLimits limits, CompanyProfile profile) {
    if (limits.licenseState() == LimitState.LIMITED) {
      List<String> codes =
          profile.licenses() == null
              ? List.of()
              : profile.licenses().stream().map(License::code).toList();
      return licenseJudge.judge(limits.licenseRows(), codes);
    }
    return limits.licenseState() == LimitState.NONE
        ? new LicenseJudgement(QualificationStatus.MET, List.of(), List.of())
        : new LicenseJudgement(QualificationStatus.UNKNOWN, List.of(), List.of(notCollected()));
  }

  private static QualificationReason notCollected() {
    return new QualificationReason("LIMIT_NOT_COLLECTED", null, null, null, null, null);
  }

  private static QualificationStatus worse(QualificationStatus a, QualificationStatus b) {
    if (a == QualificationStatus.NOT_MET || b == QualificationStatus.NOT_MET) {
      return QualificationStatus.NOT_MET;
    }
    if (a == QualificationStatus.UNKNOWN || b == QualificationStatus.UNKNOWN) {
      return QualificationStatus.UNKNOWN;
    }
    return QualificationStatus.MET;
  }
}
