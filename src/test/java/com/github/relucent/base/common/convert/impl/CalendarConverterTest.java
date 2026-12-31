package com.github.relucent.base.common.convert.impl;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;

import org.junit.Assert;
import org.junit.Test;

import com.github.relucent.base.common.time.ZoneUtil;

/**
 * {@link CalendarConverter} 单元测试
 */
public class CalendarConverterTest {

    @Test
    public void testConvertFromEpochMilli() {
        Calendar calendar = CalendarConverter.INSTANCE.convert(0L, Calendar.class);
        Assert.assertNotNull(calendar);
        Assert.assertEquals(0L, calendar.getTimeInMillis());
    }

    @Test
    public void testConvertFromDate() {
        Date date = new Date(0L);
        Calendar calendar = CalendarConverter.INSTANCE.convert(date, Calendar.class);
        Assert.assertNotNull(calendar);
        Assert.assertEquals(date.getTime(), calendar.getTimeInMillis());
    }

    @Test
    public void testConvertFromCalendar() {
        Calendar source = Calendar.getInstance();
        Assert.assertSame(source, CalendarConverter.INSTANCE.convert(source, Calendar.class));
    }

    @Test
    public void testConvertToConcreteType() {
        // 目标类型为具体实现类时，构造对应类型的实例并设置时间
        Calendar calendar = CalendarConverter.INSTANCE.convert(0L, GregorianCalendar.class);
        Assert.assertTrue(calendar instanceof GregorianCalendar);
        Assert.assertEquals(0L, calendar.getTimeInMillis());
    }

    @Test
    public void testConvertFromIllegalText() {
        // 无法解析的文本，按转换失败处理返回 null
        Assert.assertNull(CalendarConverter.INSTANCE.convert("not-a-date", Calendar.class));
    }

    @Test
    public void testConvertFromZonedDateTimeKeepsZone() {
        ZonedDateTime zdt = ZonedDateTime.of(2025, 11, 14, 17, 0, 0, 0, ZoneId.of("Asia/Shanghai"));
        Calendar calendar = CalendarConverter.INSTANCE.convert(zdt, Calendar.class);
        Assert.assertNotNull(calendar);
        Assert.assertEquals(zdt.toInstant().toEpochMilli(), calendar.getTimeInMillis());
        Assert.assertEquals(ZoneId.of("Asia/Shanghai"), calendar.getTimeZone().toZoneId());
    }

    @Test
    public void testConvertFromTextKeepsOffset() {
        Calendar calendar = CalendarConverter.INSTANCE.convert("2025-11-14T17:00:00+08:00", Calendar.class);
        Assert.assertNotNull(calendar);
        Assert.assertEquals(1763110800000L, calendar.getTimeInMillis());
        Assert.assertEquals(8 * 3600 * 1000, calendar.getTimeZone().getRawOffset());
    }

    @Test
    public void testConvertWithoutZoneUsesDefaultZone() {
        ZoneId original = ZoneUtil.getDefaultZoneId();
        try {
            ZoneUtil.setDefaultZoneId(ZoneId.of("UTC"));
            Calendar calendar = CalendarConverter.INSTANCE.convert("2025-11-14 17:00:00", Calendar.class);
            Assert.assertNotNull(calendar);
            Assert.assertEquals(ZoneId.of("UTC"), calendar.getTimeZone().toZoneId());
        } finally {
            ZoneUtil.setDefaultZoneId(original);
        }
    }

    @Test
    public void testConvertNull() {
        Assert.assertNull(CalendarConverter.INSTANCE.convert(null, Calendar.class));
    }
}
