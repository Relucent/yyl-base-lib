package com.github.relucent.base.common.time;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAccessor;

import org.junit.Assert;
import org.junit.Test;

import com.github.relucent.base.common.constant.ZoneIdConstant;

public class OffsetDateTimeUtilTest {

    @Test
    public void testParse() {

        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);

        for (DateTimeFormatter formatter : new DateTimeFormatter[] { //
                DateTimeFormatter.BASIC_ISO_DATE, //
                DateTimeFormatter.ISO_DATE, //
                DateTimeFormatter.ISO_TIME, //
                DateTimeFormatter.ISO_DATE_TIME, //
                DateTimeFormatter.ISO_LOCAL_DATE, //
                DateTimeFormatter.ISO_LOCAL_TIME, //
                DateTimeFormatter.ISO_LOCAL_DATE_TIME, //
                DateTimeFormatter.ISO_OFFSET_DATE, //
                DateTimeFormatter.ISO_OFFSET_TIME, //
                DateTimeFormatter.ISO_OFFSET_DATE_TIME, //
                DateTimeFormatter.ISO_ORDINAL_DATE, //
                DateTimeFormatter.ISO_ZONED_DATE_TIME, //
                DateTimeFormatter.RFC_1123_DATE_TIME, //
                DateTimeFormatter.ISO_INSTANT, //
        }) {
            OffsetDateTime now = OffsetDateTime.now();
            String text = formatter.format(now);
            TemporalAccessor temporal = formatter.parse(text);
            // 参考值经过 toEpochMilli 后只有毫秒精度，因此比较时对齐到毫秒，
            // 避免因为纳秒部分（如 .123456789）导致断言随机失败
            long expectedMillis = TemporalAccessorUtil.toEpochMilli(temporal);
            OffsetDateTime actual = OffsetDateTimeUtil.parse(text);
            Assert.assertEquals("formatter=" + formatter + ", text=" + text, //
                    expectedMillis, actual.toInstant().toEpochMilli());
        }
    }

    @Test
    public void testParseByDateTimeParser() {
        OffsetDateTime odt = OffsetDateTimeUtil.parse("2026-1-2T1:2:3+0800");
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 1, 2, 3), odt.toLocalDateTime());
        Assert.assertEquals(ZoneOffset.ofHours(8), odt.getOffset());
        Assert.assertThrows(DateTimeParseException.class, () -> OffsetDateTimeUtil.parse("2025-13-40"));
    }

    @Test
    public void testToEpochMilli() {
        OffsetDateTime odt = OffsetDateTime.parse("2026-01-02T03:04:05+08:00");
        Assert.assertEquals(Long.valueOf(odt.toInstant().toEpochMilli()), OffsetDateTimeUtil.toEpochMilli(odt));
        Assert.assertNull(OffsetDateTimeUtil.toEpochMilli(null));
    }
}
