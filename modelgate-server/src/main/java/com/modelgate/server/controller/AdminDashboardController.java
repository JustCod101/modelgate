package com.modelgate.server.controller;

import com.modelgate.server.common.Result;
import com.modelgate.server.domain.entity.UsageDaily;
import com.modelgate.server.domain.vo.DashboardOverviewVO;
import com.modelgate.server.domain.vo.UsageStatVO;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.repository.TenantRepository;
import com.modelgate.server.repository.UsageDailyRepository;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 管理面板数据控制器 — /admin/dashboard
 *
 * 接口列表：
 * - GET /admin/dashboard/overview     全局概览（今日请求数/Token/成本/活跃模型数）
 * - GET /admin/dashboard/costs        成本分析（按模型维度，指定日期范围）
 * - GET /admin/dashboard/usage        用量趋势（按日期聚合时序数据）
 * - GET /admin/dashboard/top-tenants  Top-N 租户用量排行
 */
@RestController
@RequestMapping("/admin/dashboard")
public class AdminDashboardController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final UsageDailyRepository usageDailyRepository;
    private final TenantRepository tenantRepository;
    private final ModelConfigRepository modelConfigRepository;
    private final ReactiveRedisTemplate<String, String> redisTemplate;

    public AdminDashboardController(UsageDailyRepository usageDailyRepository,
                                     TenantRepository tenantRepository,
                                     ModelConfigRepository modelConfigRepository,
                                     ReactiveRedisTemplate<String, String> redisTemplate) {
        this.usageDailyRepository = usageDailyRepository;
        this.tenantRepository = tenantRepository;
        this.modelConfigRepository = modelConfigRepository;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 全局概览 — 优先从 Redis 读取今日实时数据
     *
     * Redis Key:
     * - usage:requests:*:{today}  → 各租户今日请求数
     * - usage:tokens:*:{today}    → 各租户今日 Token (Hash: total)
     * - usage:cost:*:{today}      → 各租户今日成本
     */
    @GetMapping("/overview")
    public Mono<Result<DashboardOverviewVO>> overview() {
        String today = LocalDate.now(ZONE).format(DATE_FMT);

        // 并行查询：Redis 实时数据 + DB 统计
        Mono<Long> requestsMono = sumRedisKeys("usage:requests:*:" + today);
        Mono<Long> tokensMono = sumRedisHashField("usage:tokens:*:" + today, "total");
        Mono<Long> costMono = sumRedisKeys("usage:cost:*:" + today);
        Mono<Long> activeTenantsMono = tenantRepository.countByStatus("ACTIVE");
        Mono<Long> activeModelsMono = modelConfigRepository.findAllActive().count();

        return Mono.zip(requestsMono, tokensMono, costMono, activeTenantsMono, activeModelsMono)
                .map(tuple -> {
                    DashboardOverviewVO vo = new DashboardOverviewVO();
                    vo.setTodayRequests(tuple.getT1());
                    vo.setTodayTokens(tuple.getT2());
                    vo.setTodayCostCents(tuple.getT3());
                    vo.setActiveTenants(tuple.getT4().intValue());
                    vo.setActiveModels(tuple.getT5().intValue());
                    return Result.ok(vo);
                });
    }

    /**
     * 成本分析 — 按模型维度聚合（从 usage_daily 查询）
     */
    @GetMapping("/costs")
    public Mono<Result<List<UsageStatVO>>> costs(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        if (from == null) from = LocalDate.now(ZONE).minusDays(30);
        if (to == null) to = LocalDate.now(ZONE);

        return usageDailyRepository.aggregateByModel(from, to)
                .map(this::toUsageStatVO)
                .collectList()
                .map(Result::ok);
    }

    /**
     * 用量趋势 — 按日期聚合（供前端图表渲染）
     */
    @GetMapping("/usage")
    public Mono<Result<List<UsageStatVO>>> usage(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        if (from == null) from = LocalDate.now(ZONE).minusDays(7);
        if (to == null) to = LocalDate.now(ZONE);

        return usageDailyRepository.aggregateByDate(from, to)
                .map(this::toUsageStatVO)
                .collectList()
                .map(Result::ok);
    }

    /**
     * Top-N 租户用量排行（按成本降序）
     */
    @GetMapping("/top-tenants")
    public Mono<Result<List<Map<String, Object>>>> topTenants(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        if (from == null) from = LocalDate.now(ZONE).minusDays(30);
        if (to == null) to = LocalDate.now(ZONE);

        return usageDailyRepository.aggregateByTenant(from, to)
                .take(limit)
                .flatMap(daily ->
                        tenantRepository.findById(daily.getTenantId())
                                .map(tenant -> Map.<String, Object>of(
                                        "tenantId", daily.getTenantId(),
                                        "tenantName", tenant.getName(),
                                        "requestCount", daily.getRequestCount() != null ? daily.getRequestCount() : 0,
                                        "totalTokens", daily.getTotalTokens() != null ? daily.getTotalTokens() : 0L,
                                        "costCents", daily.getCostCents() != null ? daily.getCostCents() : 0L
                                ))
                                .defaultIfEmpty(Map.of(
                                        "tenantId", daily.getTenantId(),
                                        "tenantName", "未知",
                                        "requestCount", daily.getRequestCount() != null ? daily.getRequestCount() : 0,
                                        "totalTokens", daily.getTotalTokens() != null ? daily.getTotalTokens() : 0L,
                                        "costCents", daily.getCostCents() != null ? daily.getCostCents() : 0L
                                ))
                )
                .collectList()
                .map(Result::ok);
    }

    // ==================== 辅助方法 ====================

    /**
     * 汇总匹配 pattern 的 Redis String Key 值
     */
    private Mono<Long> sumRedisKeys(String pattern) {
        return redisTemplate.keys(pattern)
                .flatMap(key -> redisTemplate.opsForValue().get(key)
                        .map(val -> {
                            try { return Long.parseLong(val); }
                            catch (NumberFormatException e) { return 0L; }
                        })
                        .defaultIfEmpty(0L))
                .reduce(0L, Long::sum);
    }

    /**
     * 汇总匹配 pattern 的 Redis Hash Key 中指定 field 的值
     */
    private Mono<Long> sumRedisHashField(String pattern, String field) {
        return redisTemplate.keys(pattern)
                .flatMap(key -> redisTemplate.opsForHash().get(key, field)
                        .map(val -> {
                            try { return Long.parseLong(val.toString()); }
                            catch (NumberFormatException e) { return 0L; }
                        })
                        .defaultIfEmpty(0L))
                .reduce(0L, Long::sum);
    }

    private UsageStatVO toUsageStatVO(UsageDaily daily) {
        UsageStatVO vo = new UsageStatVO();
        vo.setModelName(daily.getModelName());
        vo.setDate(daily.getDate() != null ? daily.getDate().toString() : null);
        vo.setRequestCount(daily.getRequestCount());
        vo.setTotalTokens(daily.getTotalTokens());
        vo.setCostCents(daily.getCostCents());
        vo.setAvgLatencyMs(daily.getAvgLatencyMs());
        vo.setP99LatencyMs(daily.getP99LatencyMs());
        return vo;
    }
}
