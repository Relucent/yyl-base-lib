package com.github.relucent.base.common.convert.impl;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import org.junit.Assert;
import org.junit.Test;

import com.github.relucent.base.common.convert.ConvertUtil;

/**
 * {@link ZoneOffsetConverter} 单元测试
 */
public class ZoneOffsetConverterTest {

    @Test
    public void testConvertFromZoneOffset() {
        ZoneOffset source = ZoneOffset.ofHours(8);
        Assert.assertSame(source, ZoneOffsetConverter.INSTANCE.convert(source, ZoneOffset.class));
        Assert.assertSame(source, ConvertUtil.convert(source, ZoneOffset.class));
    }

    @Test
    public void testConvertFromText() {
        Assert.assertEquals(ZoneOffset.ofHours(8), ConvertUtil.convert("+08:00", ZoneOffset.class));
        Assert.assertEquals(ZoneOffset.ofHours(8), ConvertUtil.convert("+0800", ZoneOffset.class));
        Assert.assertEquals(ZoneOffset.UTC, ConvertUtil.convert("Z", ZoneOffset.class));
        // 区域时区没有固定偏移量，按转换失败处理
        Assert.assertNull(ConvertUtil.convert("Asia/Shanghai", ZoneOffset.class));
        Assert.assertNull(ConvertUtil.convert("garbage", ZoneOffset.class));
    }

    @Test
    public void testConvertFromTemporal() {
        ZonedDateTime zonedDateTime = ZonedDateTime.of(2025, 11, 14, 17, 0, 0, 0, ZoneId.of("Asia/Shanghai"));
        Assert.assertEquals(ZoneOffset.ofHours(8), ConvertUtil.convert(zonedDateTime, ZoneOffset.class));
        Assert.assertEquals(ZoneOffset.ofHours(-5),
                ConvertUtil.convert(OffsetDateTime.parse("2025-11-14T17:00:00-05:00"), ZoneOffset.class));
    }

    @Test
    public void testConvertNull() {
        Assert.assertNull(ZoneOffsetConverter.INSTANCE.convert(null, ZoneOffset.class));
    }
}
