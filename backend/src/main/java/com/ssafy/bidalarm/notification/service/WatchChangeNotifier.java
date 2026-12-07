package com.ssafy.bidalarm.notification.service;

import com.ssafy.bidalarm.notification.dto.NewNotification;
import com.ssafy.bidalarm.notification.mapper.WatchChangeMapper;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 찜한 공고 변경·취소 알림 만들기. FR-NOTI-01.4 (정한 것 2·3·4·13·14·16).
 *
 * <p>변경·취소 두 목록을 합쳐 저장한다. 다시 보내지 않음은 UK(대상 = 공고번호-차수)가 맡는다.
 */
@Component
public class WatchChangeNotifier {

  private final WatchChangeMapper mapper;
  private final NotificationWriter writer;

  public WatchChangeNotifier(WatchChangeMapper mapper, NotificationWriter writer) {
    this.mapper = mapper;
    this.writer = writer;
  }

  /** 새로 저장된 알림 건수를 돌려준다. */
  public int run() {
    List<NewNotification> all = new ArrayList<>(mapper.findChangeTargets());
    all.addAll(mapper.findCancelTargets());
    return writer.saveAll(all);
  }
}
