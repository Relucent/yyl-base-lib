package com.github.relucent.base.common.time;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalQueries;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

import com.github.relucent.base.common.constant.ZoneIdConstant;

public class DateTimeParserTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");

    @After
    public void after() {
        ZoneUtil.setDefaultZoneId(null);
    }

    // ===================== 时区优先级 =====================

    @Test
    public void testParseOffsetIgnoresDefaultZone() {
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14T17:00:00+08:00", ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 17, 0), zdt.toLocalDateTime());
        Assert.assertEquals(ZoneOffset.ofHours(8), zdt.getOffset());
        Assert.assertEquals(Instant.parse("2025-11-14T09:00:00Z"), zdt.toInstant());
    }

    @Test
    public void testParseZoneRegion() {
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14T17:00:00[Asia/Shanghai]", NEW_YORK);
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 17, 0), zdt.toLocalDateTime());
        Assert.assertEquals(SHANGHAI, zdt.getZone());
        Assert.assertEquals(ZoneOffset.ofHours(8), zdt.getOffset());
    }

    @Test
    public void testParseOffsetAndZoneRegion() {
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14T17:00:00+08:00[Asia/Shanghai]", NEW_YORK);
        Assert.assertEquals(SHANGHAI, zdt.getZone());
        Assert.assertEquals(Instant.parse("2025-11-14T09:00:00Z"), zdt.toInstant());
    }

    @Test
    public void testParseZulu() {
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14T17:00:00Z", SHANGHAI);
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 17, 0), zdt.toLocalDateTime());
        Assert.assertEquals(ZoneOffset.UTC, zdt.getOffset());
        Assert.assertEquals(Instant.parse("2025-11-14T17:00:00Z"), zdt.toInstant());
    }

    @Test
    public void testParseOffsetDateOnly() {
        ZonedDateTime zdt = DateTimeParser.parse("2026-01-02+08:00", NEW_YORK);
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 0, 0), zdt.toLocalDateTime());
        Assert.assertEquals(ZoneOffset.ofHours(8), zdt.getOffset());
        Assert.assertEquals(Instant.parse("2026-01-01T16:00:00Z"), zdt.toInstant());
    }

    @Test
    public void testParseLocalUsesGivenDefaultZone() {
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14 17:00:00", NEW_YORK);
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 17, 0), zdt.toLocalDateTime());
        Assert.assertEquals(NEW_YORK, zdt.getZone());
    }

    @Test
    public void testParseNullZoneIdThrows() {
        Assert.assertThrows(NullPointerException.class, //
                () -> DateTimeParser.parse("2025-11-14 17:00:00", (ZoneId) null));
    }
    @Test
    public void testParseSingleArgUsesDefaultZone() {
        ZoneUtil.setDefaultZoneId(ZoneIdConstant.UTC);
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14");
        Assert.assertEquals(ZoneIdConstant.UTC, zdt.getZone());
        Assert.assertEquals(Instant.parse("2025-11-14T00:00:00Z"), zdt.toInstant());
    }

    // ===================== 缺失项补全 =====================

    @Test
    public void testParseDateOnlyCompletesMidnight() {
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14", ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 0, 0), zdt.toLocalDateTime());
    }

    @Test
    public void testParseTimeOnlyCompletesEpochDate() {
        ZonedDateTime zdt = DateTimeParser.parse("17:00:00", ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(1970, 1, 1, 17, 0), zdt.toLocalDateTime());
        Assert.assertEquals(ZoneIdConstant.UTC, zdt.getZone());
    }

    @Test
    public void testParseYearAndYearMonth() {
        Assert.assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0),
                DateTimeParser.parse("2026", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0),
                DateTimeParser.parse("2026-11", ZoneIdConstant.UTC).toLocalDateTime());
    }

    @Test
    public void testParseHourOnly() {
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14 13", ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 13, 0), zdt.toLocalDateTime());
    }

    // ===================== 常见格式 =====================

    @Test
    public void testParseNonPadded() {
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 1, 2, 3),
                DateTimeParser.parse("26-1-2T1:2:3", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 17, 2),
                DateTimeParser.parse("2026-1-2 5:02 pm", ZoneIdConstant.UTC).toLocalDateTime());
        // 月日时分秒省略前导零，三种分隔符与 T/空格分隔
        Assert.assertEquals(LocalDateTime.of(2025, 1, 4, 0, 0),
                DateTimeParser.parse("2025-1-4", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 1, 4, 9, 5, 3),
                DateTimeParser.parse("2025-1-4 9:5:3", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 1, 4, 9, 5),
                DateTimeParser.parse("2025.1.4 9:5", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 1, 4, 1, 2, 3),
                DateTimeParser.parse("2025/1/4T1:2:3", ZoneIdConstant.UTC).toLocalDateTime());
        // 非补零日期同样支持偏移、12 小时制、中文与美式
        ZonedDateTime zdt = DateTimeParser.parse("2025-1-4 1:2:3+08:00", ZoneIdConstant.UTC);
        Assert.assertEquals(Instant.parse("2025-01-03T17:02:03Z"), zdt.toInstant());
        Assert.assertEquals(LocalDateTime.of(2025, 1, 4, 13, 2),
                DateTimeParser.parse("2025-1-4 1:2 pm", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 1, 4, 1, 2, 3),
                DateTimeParser.parse("2025年1月4日 1:2:3", SHANGHAI).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 1, 4, 0, 0),
                DateTimeParser.parse("1/4/2025", ZoneIdConstant.UTC).toLocalDateTime());
    }

    @Test
    public void testParseChineseAndUsStyle() {
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 1, 2, 3),
                DateTimeParser.parse("2026年1月2日 1:2:3", SHANGHAI).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 17, 2),
                DateTimeParser.parse("11/14/2025 5:02 PM", ZoneIdConstant.UTC).toLocalDateTime());
    }

    @Test
    public void testParseTextual() {
        Assert.assertEquals(LocalDateTime.of(2017, 6, 30, 14, 40),
                DateTimeParser.parse("30 Jun 2017 2:40 PM", ZoneIdConstant.UTC).toLocalDateTime());
        ZonedDateTime zdt = DateTimeParser.parse("Fri Nov 14 17:00:00 GMT 2025", ZoneIdConstant.UTC);
        Assert.assertEquals(Instant.parse("2025-11-14T17:00:00Z"), zdt.toInstant());
    }

    @Test
    public void testParseCompact() {
        Assert.assertEquals(LocalDateTime.of(2026, 11, 2, 12, 3, 4),
                DateTimeParser.parse("20261102120304", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2026, 11, 2, 12, 3, 4, 123_000_000),
                DateTimeParser.parse("20261102120304123", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0),
                DateTimeParser.parse("202611", ZoneIdConstant.UTC).toLocalDateTime());
    }

    @Test
    public void testParseOrdinalAndBasicIso() {
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 0, 0),
                DateTimeParser.parse("2025-318", ZoneIdConstant.UTC).toLocalDateTime());
        ZonedDateTime zdt = DateTimeParser.parse("20261231+0800", ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(2026, 12, 31, 0, 0), zdt.toLocalDateTime());
        Assert.assertEquals(ZoneOffset.ofHours(8), zdt.getOffset());
    }

    @Test
    public void testParseTrim() {
        ZonedDateTime zdt = DateTimeParser.parse("  2025-11-14  ", ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 0, 0), zdt.toLocalDateTime());
    }

    // ===================== Unix 时间戳 =====================

    @Test
    public void testParseTimestamp() {
        Instant expected = Instant.ofEpochMilli(1700000000000L);
        Assert.assertEquals(expected, DateTimeParser.parse("1700000000000", SHANGHAI).toInstant());
        Assert.assertEquals(expected, DateTimeParser.parse("1700000000", SHANGHAI).toInstant());
        Assert.assertEquals(Instant.ofEpochMilli(-1700000000000L),
                DateTimeParser.parse("-1700000000000", SHANGHAI).toInstant());
    }

    @Test
    public void testParseTimestampUsesDefaultZone() {
        ZonedDateTime zdt = DateTimeParser.parse("1700000000000", SHANGHAI);
        Assert.assertEquals(SHANGHAI, zdt.getZone());
        Assert.assertEquals(LocalDateTime.of(2023, 11, 15, 6, 13, 20), zdt.toLocalDateTime());
    }

    // ===================== 转换与异常 =====================

    @Test
    public void testConversions() {
        ZonedDateTime zdt = DateTimeParser.parse("2025-11-14T17:00:00+08:00", ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 17, 0), zdt.toLocalDateTime());
        Assert.assertEquals(OffsetDateTime.of(2025, 11, 14, 17, 0, 0, 0, ZoneOffset.ofHours(8)),
                zdt.toOffsetDateTime());
        Date date = Date.from(zdt.toInstant());
        Assert.assertEquals(Instant.parse("2025-11-14T09:00:00Z").toEpochMilli(), date.getTime());
        Calendar calendar = GregorianCalendar.from(zdt);
        Assert.assertEquals(date, calendar.getTime());
        Assert.assertEquals(ZoneOffset.ofHours(8),
                calendar.getTimeZone().toZoneId().getRules().getOffset(zdt.toInstant()));
    }

    @Test
    public void testParseInvalidThrows() {
        Assert.assertThrows(NullPointerException.class, () -> DateTimeParser.parse((String) null));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse(""));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("   "));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("not-a-date"));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("2025-13-40"));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("2025-11-14 25:00:00"));
    }

    @Test
    public void testParseRejectsInvalidCalendarDate() {
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("2025-02-30", ZoneIdConstant.UTC));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("2025-02-29", ZoneIdConstant.UTC));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("2025-04-31", ZoneIdConstant.UTC));
        Assert.assertThrows(DateTimeParseException.class,
                () -> DateTimeParser.parse("2025-11-14 24:00:00", ZoneIdConstant.UTC));
        Assert.assertEquals(LocalDateTime.of(2024, 2, 29, 0, 0),
                DateTimeParser.parse("2024-02-29", ZoneIdConstant.UTC).toLocalDateTime());
    }

    // ===================== 解析配置 =====================

    @Test
    public void testParseOptionsTimestampMode() {
        DateTimeParseOptions reject = DateTimeParseOptions.DEFAULT//
                .withTimestampMode(DateTimeParseOptions.TimestampMode.REJECT).withDefaultZoneId(SHANGHAI);
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("1700000000", reject));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("1700000000000", reject));

        DateTimeParseOptions millis = DateTimeParseOptions.DEFAULT//
                .withTimestampMode(DateTimeParseOptions.TimestampMode.MILLIS).withDefaultZoneId(SHANGHAI);
        Assert.assertEquals(Instant.ofEpochMilli(1700000000000L), //
                DateTimeParser.parse("1700000000000", millis).toInstant());
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("1700000000", millis));

        DateTimeParseOptions seconds = DateTimeParseOptions.DEFAULT//
                .withTimestampMode(DateTimeParseOptions.TimestampMode.SECONDS).withDefaultZoneId(SHANGHAI);
        Assert.assertEquals(Instant.ofEpochSecond(1700000000L), //
                DateTimeParser.parse("1700000000", seconds).toInstant());
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("1700000000000", seconds));
    }

    @Test
    public void testParseOptionsTwoDigitYearMode() {
        DateTimeParseOptions reject = DateTimeParseOptions.DEFAULT//
                .withTwoDigitYearMode(DateTimeParseOptions.TwoDigitYearMode.REJECT).withDefaultZoneId(SHANGHAI);
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("26-1-2", reject));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("1/2/25", reject));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("26年1月2日", reject));
        Assert.assertEquals(LocalDateTime.of(2026, 1, 2, 0, 0),
                DateTimeParser.parse("2026-1-2", reject).toLocalDateTime());
    }

    @Test
    public void testParseOptionsDateOrder() {
        // 默认按美式「月/日/年」解释，支持点分隔与两位年份
        Assert.assertEquals(LocalDateTime.of(2025, 1, 2, 0, 0),
                DateTimeParser.parse("1/2/2025", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 1, 2, 0, 0),
                DateTimeParser.parse("1/2/25", ZoneIdConstant.UTC).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 1, 2, 0, 0),
                DateTimeParser.parse("1.2.2025", ZoneIdConstant.UTC).toLocalDateTime());

        DateTimeParseOptions dayMonth = DateTimeParseOptions.DEFAULT//
                .withDateOrder(DateTimeParseOptions.DateOrder.DAY_MONTH).withDefaultZoneId(ZoneIdConstant.UTC);
        Assert.assertEquals(LocalDateTime.of(2025, 2, 1, 0, 0),
                DateTimeParser.parse("1/2/2025", dayMonth).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 0, 0),
                DateTimeParser.parse("14/11/2025", dayMonth).toLocalDateTime());

        DateTimeParseOptions unambiguous = DateTimeParseOptions.DEFAULT//
                .withDateOrder(DateTimeParseOptions.DateOrder.UNAMBIGUOUS).withDefaultZoneId(ZoneIdConstant.UTC);
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("1/2/2025", unambiguous));
        Assert.assertThrows(DateTimeParseException.class, () -> DateTimeParser.parse("1/2/25", unambiguous));
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 0, 0),
                DateTimeParser.parse("11/14/2025", unambiguous).toLocalDateTime());
        Assert.assertEquals(LocalDateTime.of(2025, 11, 14, 0, 0),
                DateTimeParser.parse("14/11/2025", unambiguous).toLocalDateTime());
    }

    @Test
    public void testParseRawDoesNotFillZone() {
        Assert.assertNull(TemporalAccessorUtil.parse("2025-11-14 17:00:00")//
                .query(TemporalQueries.zoneId()));
    }
}
