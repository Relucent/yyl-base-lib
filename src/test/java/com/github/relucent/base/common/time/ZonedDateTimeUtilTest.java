package com.github.relucent.base.common.time;

import java.time.ZonedDateTime;

import org.junit.Assert;
import org.junit.Test;

/**
 * {@link ZonedDateTimeUtil} 单元测试
 */
public class ZonedDateTimeUtilTest {

    @Test
    public void testToEpochMilli() {
        ZonedDateTime zdt = ZonedDateTime.parse("2026-01-02T03:04:05+08:00");
        Assert.assertEquals(Long.valueOf(zdt.toInstant().toEpochMilli()), ZonedDateTimeUtil.toEpochMilli(zdt));
        Assert.assertNull(ZonedDateTimeUtil.toEpochMilli(null));
    }
}
