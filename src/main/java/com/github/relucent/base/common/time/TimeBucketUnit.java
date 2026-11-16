package com.github.relucent.base.common.time;

/**
 * 时间分桶。<br>
 */
public class TimeBucketUnit {

    public static final TimeBucketUnit SECOND = new TimeBucketUnit(1_000L);
    public static final TimeBucketUnit MINUTE = new TimeBucketUnit(60_000L);
    public static final TimeBucketUnit HOUR = new TimeBucketUnit(3_600_000L);
    public static final TimeBucketUnit DAY = new TimeBucketUnit(86_400_000L);

    /** 分桶间隔（毫秒） */
    private final long intervalMs;

    public TimeBucketUnit(long intervalMs) {
        this.intervalMs = intervalMs;
    }

    /**
     * 获取桶号
     */
    public long getBucketIndex(long ts) {
        return Math.floorDiv(ts, intervalMs);
    }

    /**
     * 根据时间戳获取桶起始毫秒
     */
    public long getBucketStart(long ts) {
        return getBucketStartByIndex(getBucketIndex(ts));
    }

    /**
     * 根据桶号获取桶起始毫秒
     */
    public long getBucketStartByIndex(long bucket) {
        return Math.multiplyExact(bucket, intervalMs);
    }

    /**
     * 根据时间戳获取桶结束毫秒（包含）
     */
    public long getBucketLastMs(long ts) {
        return Math.addExact(getBucketStart(ts), intervalMs) - 1;
    }

    public long getIntervalMs() {
        return intervalMs;
    }
}