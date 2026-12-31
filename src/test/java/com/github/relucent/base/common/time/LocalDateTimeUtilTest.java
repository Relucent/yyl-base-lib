package com.github.relucent.base.common.time;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;

import org.junit.Assert;
import org.junit.Test;

public class LocalDateTimeUtilTest {

    @Test
    public void testParse() {
        for (String pattern : Arrays.asList( //
                "yyyy-MM-dd HH:mm:ss", //
                "yyyy-MM-dd'T'HH:mm:ss.SSS", //
                "yyyy-MM-dd HH:mm:ss.SSS", //
                "yyyy-MM-dd HH:mm", //
                "yyyy-MM-dd HH", //
                "yyyy-MM-dd", //
                "yyyy-MM", //
                "d MMM yyyy h:m a", //
                "MMM d, yyyy HH:mm", //
                "MMM d, yyyy", //
                "MM/dd/yyyy", //
                "yyyyMMdd", //
                "yyyyMM", //
                "yyyy")) {
            LocalDateTime datetime = LocalDateTime.now();
            String source = LocalDateTimeUtil.format(datetime, pattern);
            LocalDateTime parsed = LocalDateTimeUtil.parse(source, pattern);
            String actual = LocalDateTimeUtil.format(parsed, pattern);
            String expected = LocalDateTimeUtil.format(LocalDateTimeUtil.parse(actual, pattern), pattern);
            Assert.assertEquals(expected, actual);
        }
    }

    @Test
    public void testParseByDateTimeParser() {
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 1, 2, 3), LocalDateTimeUtil.parse("2026-1-2 1:2:3"));
        Assert.assertThrows(DateTimeParseException.class, () -> LocalDateTimeUtil.parse("2025-13-40"));
    }

    @Test
    public void testToEpochMilli() {
        ZoneUtil.setDefaultZoneId(java.time.ZoneId.of("Asia/Shanghai"));
        try {
            LocalDateTime datetime = LocalDateTime.of(2026, 1, 2, 1, 2, 3);
            long expected = LocalDateTime.of(2026, 1, 2, 1, 2, 3)//
                    .atZone(java.time.ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli();
            Assert.assertEquals(Long.valueOf(expected), LocalDateTimeUtil.toEpochMilli(datetime));
            Assert.assertEquals(Long.valueOf(expected),
                    LocalDateTimeUtil.toEpochMilli(datetime, java.time.ZoneId.of("Asia/Shanghai")));
            Assert.assertNull(LocalDateTimeUtil.toEpochMilli(null));
            Assert.assertNull(LocalDateTimeUtil.toEpochMilli(null, java.time.ZoneId.of("Asia/Shanghai")));
        } finally {
            ZoneUtil.setDefaultZoneId(null);
        }
    }
}
