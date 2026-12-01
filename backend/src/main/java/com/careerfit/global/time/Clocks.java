package com.careerfit.global.time;

import java.time.Clock;
import java.time.ZoneId;

/**
 * 서비스 시간대는 Asia/Seoul로 통일한다.
 * 현재 시각은 LocalDateTime.now() 대신 주입받은 Clock으로 구한다. 테스트에서 시간을 고정하기 위해서다.
 */
public final class Clocks {

    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private Clocks() {
    }

    public static Clock seoul() {
        return Clock.system(SEOUL);
    }
}
