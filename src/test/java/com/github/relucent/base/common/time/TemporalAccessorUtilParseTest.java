package com.github.relucent.base.common.time;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

import com.github.relucent.base.common.constant.ZoneIdConstant;

public class TemporalAccessorUtilParseTest {

    @After
    public void after() {
        ZoneUtil.setDefaultZoneId(null);
    }

    // ===================== Unix 时间戳字符串 =====================

    @Test
    public void testParseUnixTimestampMillis() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        TemporalAccessor ta = TemporalAccessorUtil.parse("1700000000000");
        OffsetDateTime odt = OffsetDateTimeUtil.parse("1700000000000");
        // 13 位视为毫秒
        Assert.assertEquals(1700000000000L, TemporalAccessorUtil.toEpochMilli(ta));
        Assert.assertEquals(1700000000000L, odt.toInstant().toEpochMilli());
    }

    @Test
    public void testParseUnixTimestampSeconds() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        TemporalAccessor ta = TemporalAccessorUtil.parse("1700000000");
        // 10 位视为秒 -> 等效毫秒
        Assert.assertEquals(1700000000000L, TemporalAccessorUtil.toEpochMilli(ta));
    }

    @Test
    public void testParseTimestampNegative() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        TemporalAccessor ta = TemporalAccessorUtil.parse("-1700000000000");
        Assert.assertEquals(-1700000000000L, TemporalAccessorUtil.toEpochMilli(ta));
    }

    // ===================== trim =====================

    @Test
    public void testParseTrim() {
        TemporalAccessor ta = TemporalAccessorUtil.parse("  2025-11-14  ");
        Assert.assertNotNull(ta);
        Assert.assertEquals(2025, ta.get(ChronoField.YEAR));
        Assert.assertEquals(11, ta.get(ChronoField.MONTH_OF_YEAR));
        Assert.assertEquals(14, ta.get(ChronoField.DAY_OF_MONTH));
    }

    // ===================== 扩展格式覆盖 =====================

    @Test
    public void testParseUsStyle() {
        TemporalAccessor ta = TemporalAccessorUtil.parse("11/14/2025");
        Assert.assertEquals(2025, ta.get(ChronoField.YEAR));
        Assert.assertEquals(11, ta.get(ChronoField.MONTH_OF_YEAR));
        Assert.assertEquals(14, ta.get(ChronoField.DAY_OF_MONTH));
    }

    @Test
    public void testParseChinese() {
        TemporalAccessor ta = TemporalAccessorUtil.parse("2025年11月14日");
        Assert.assertEquals(2025, ta.get(ChronoField.YEAR));
        Assert.assertEquals(11, ta.get(ChronoField.MONTH_OF_YEAR));
        Assert.assertEquals(14, ta.get(ChronoField.DAY_OF_MONTH));
    }

    @Test
    public void testParseAmPm() {
        TemporalAccessor ta = TemporalAccessorUtil.parse("05:00 PM");
        LocalDateTime ldt = TemporalAccessorUtil.toLocalDateTime(ta);
        Assert.assertEquals(17, ldt.getHour());
        Assert.assertEquals(0, ldt.getMinute());
    }

    @Test
    public void testParseCommaFraction() {
        TemporalAccessor ta = TemporalAccessorUtil.parse("17:00:00,123");
        LocalDateTime ldt = TemporalAccessorUtil.toLocalDateTime(ta);
        Assert.assertEquals(17, ldt.getHour());
        Assert.assertEquals(123_000_000, ldt.getNano());
    }

    @Test
    public void testParseYearMonth() {
        TemporalAccessor ta = TemporalAccessorUtil.parse("2025-11");
        Assert.assertEquals(2025, ta.get(ChronoField.YEAR));
        Assert.assertEquals(11, ta.get(ChronoField.MONTH_OF_YEAR));
    }

    @Test
    public void testParseYearMonthNotConsumeFullDate() {
        // yyyy-MM 不应误吞完整日期
        TemporalAccessor ta = TemporalAccessorUtil.parse("2025-11-14");
        Assert.assertEquals(14, ta.get(ChronoField.DAY_OF_MONTH));
    }

    // ===================== 缺失项补全验证 =====================

    @Test
    public void testOffsetParseBareTimeCompletesToEpoch() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        OffsetDateTime odt = OffsetDateTimeUtil.parse("17:00:00");
        Assert.assertEquals(1970, odt.getYear());
        Assert.assertEquals(1, odt.getMonthValue());
        Assert.assertEquals(1, odt.getDayOfMonth());
        Assert.assertEquals(17, odt.getHour());
        Assert.assertEquals(ZoneOffset.UTC, odt.getOffset());
    }

    @Test
    public void testOffsetParseDateOnlyCompletesMidnight() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        OffsetDateTime odt = OffsetDateTimeUtil.parse("2025-11-14");
        Assert.assertEquals(2025, odt.getYear());
        Assert.assertEquals(11, odt.getMonthValue());
        Assert.assertEquals(14, odt.getDayOfMonth());
        Assert.assertEquals(0, odt.getHour());
        Assert.assertEquals(ZoneOffset.UTC, odt.getOffset());
    }

    @Test
    public void testZonedParseDateOnlyUsesDefaultZone() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        ZonedDateTime zdt = ZonedDateTimeUtil.parse("2025-11-14");
        Assert.assertEquals(2025, zdt.getYear());
        Assert.assertEquals(11, zdt.getMonthValue());
        Assert.assertEquals(14, zdt.getDayOfMonth());
        Assert.assertEquals(ZoneIdConstant.UTC, zdt.getZone());
    }

    @Test
    public void testParseUnparseableReturnsNull() {
        Assert.assertNull(TemporalAccessorUtil.parse("not-a-date"));
        Assert.assertNull(TemporalAccessorUtil.parse(""));
        Assert.assertNull(TemporalAccessorUtil.parse("   "));
    }

    // ===================== 非补零 / 灵活格式 =====================

    @Test
    public void testParseNonPaddedDate() {
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 0, 0),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("26-1-2")));
        Assert.assertEquals(LocalDateTime.of(2099, 1, 2, 0, 0),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("99-1-2")));
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 0, 0),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("2026/1/2")));
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 0, 0),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("2026.1.2")));
    }

    @Test
    public void testParseNonPaddedDateTime() {
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 1, 2, 3),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("26-1-2 1:2:3")));
        LocalDateTime nano = TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("26-1-2T1:2:3.4"));
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 1, 2, 3, 400_000_000), nano);
        LocalDateTime comma = TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("26-1-2 1:2:3,45"));
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 1, 2, 3, 450_000_000), comma);
    }

    @Test
    public void testParseNonPaddedTimeOnly() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(1970, 1, 1, 1, 2, 3), LocalDateTime
                .ofInstant(TemporalAccessorUtil.toInstant(TemporalAccessorUtil.parse("1:2:3")), ZoneIdConstant.UTC));
        Assert.assertEquals(LocalDateTime.of(1970, 1, 1, 1, 2, 0), LocalDateTime
                .ofInstant(TemporalAccessorUtil.toInstant(TemporalAccessorUtil.parse("1:2")), ZoneIdConstant.UTC));
        Assert.assertEquals(LocalDateTime.of(1970, 1, 1, 1, 2, 3, 450_000_000), LocalDateTime
                .ofInstant(TemporalAccessorUtil.toInstant(TemporalAccessorUtil.parse("1:2:3,45")), ZoneIdConstant.UTC));
    }

    @Test
    public void testParseAmPmLowercaseWithDate() {
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 17, 2),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("2026-1-2 5:02 pm")));
    }

    @Test
    public void testParseOffsetVariantsAndZone() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        Assert.assertEquals(OffsetDateTime.of(2026, 1, 2, 1, 2, 3, 0, ZoneOffset.ofHours(8)),
                OffsetDateTime.from(TemporalAccessorUtil.parse("2026-1-2T1:2:3+0800")));
        Assert.assertEquals(OffsetDateTime.of(2026, 1, 2, 1, 2, 3, 0, ZoneOffset.ofHours(8)),
                OffsetDateTime.from(TemporalAccessorUtil.parse("2026-1-2T1:2:3+08")));
        // 文本自带时区区域时不受默认时区影响
        Assert.assertEquals("2026-01-01T17:02:03Z",
                TemporalAccessorUtil.toInstant(TemporalAccessorUtil.parse("2026-1-2T1:2:3[Asia/Shanghai]")).toString());
    }

    @Test
    public void testParseCompactAndPartial() {
        Assert.assertEquals(LocalDateTime.of(2026, 11, 2, 12, 3, 4),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("20261102120304")));
        Assert.assertEquals(LocalDateTime.of(2026, 11, 2, 12, 3, 4, 123_000_000),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("20261102120304123")));
        Assert.assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("202611")));
        Assert.assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("2026")));
    }

    @Test
    public void testParseUsChineseAndTextual() {
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 17, 2),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("11/14/2025 5:02 PM")));
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 1, 2, 3),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("2026年1月2日 1:2:3")));
        Assert.assertEquals(LocalDateTime.of(2017, 6, 30, 14, 40),
                TemporalAccessorUtil.toLocalDateTime(TemporalAccessorUtil.parse("30 Jun 2017 2:40 PM")));
    }

    @Test
    public void testParseTextZoneOverridesDefaultZone() {
        ZoneUtil.setDefaultZoneId(ZoneId.of("America/New_York"));
        Assert.assertEquals(Instant.parse("2026-01-01T17:02:03Z"),
                TemporalAccessorUtil.toInstant(TemporalAccessorUtil.parse("2026-1-2T1:2:3+0800")));
        Assert.assertEquals(Instant.parse("2026-01-01T17:02:03Z"),
                TemporalAccessorUtil.toInstant(TemporalAccessorUtil.parse("2026-1-2T1:2:3[Asia/Shanghai]")));
        // 仅日期带偏移：时间补 00:00:00，日期按字符串偏移换算，不受默认时区影响
        Assert.assertEquals(Instant.parse("2026-01-01T16:00:00Z"),
                TemporalAccessorUtil.toInstant(TemporalAccessorUtil.parse("2026-01-02+08:00")));
        // 文本不带时区：按默认时区补齐
        Assert.assertEquals(Instant.parse("2026-01-02T06:02:03Z"),
                TemporalAccessorUtil.toInstant(TemporalAccessorUtil.parse("2026-1-2 1:2:3")));
    }

    @Test
    public void testParseInvalidValuesReturnNull() {
        Assert.assertNull(TemporalAccessorUtil.parse("2025-13-40"));
        Assert.assertNull(TemporalAccessorUtil.parse("2025-11-14 25:00:00"));
        Assert.assertNull(TemporalAccessorUtil.parse("2025/11/14T1:2:99"));
    }

    @Test
    public void testToInstantLocalTimeUsesEpochDate() {
        // 仅时间的时间对象统一按 1970-01-01 补全日期
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        Assert.assertEquals(Instant.parse("1970-01-01T17:00:00Z"),
                TemporalAccessorUtil.toInstant(LocalTime.of(17, 0)));
    }
}
