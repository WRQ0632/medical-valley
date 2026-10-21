package com.medicalvalley.server.common;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.security.UserContext;
import com.medicalvalley.server.service.AdminService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 操作日志应携带操作者、资源 ID 与请求关联 ID。 */
class OperationLogAspectTest {

    @AfterEach void cleanup() {
        UserContext.clear();
        MDC.clear();
    }

    private ListAppender<ILoggingEvent> attachAppender() {
        Logger logger = (Logger) LoggerFactory.getLogger(OperationLogAspect.class);
        var appender = new ListAppender<ILoggingEvent>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private ProceedingJoinPoint joinPoint(Object[] args) throws Throwable {
        var point = mock(ProceedingJoinPoint.class);
        var signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(AdminService.class.getMethod("deleteAdmin", long.class));
        when(point.getSignature()).thenReturn(signature);
        when(point.getTarget()).thenReturn(new Object() {});
        when(point.getArgs()).thenReturn(args);
        when(point.proceed()).thenReturn(null);
        return point;
    }

    @Test void logCarriesOperatorResourceIdAndRequestId() throws Throwable {
        UserContext.setCurrentUser(new AuthUser("张三", "park", 7L));
        MDC.put(RequestIdFilter.MDC_KEY, "abcd1234");
        var appender = attachAppender();

        new OperationLogAspect().logOperation(joinPoint(new Object[] {42L}));

        var events = appender.list;
        assertFalse(events.isEmpty());
        String message = events.get(0).getFormattedMessage();
        assertTrue(message.contains("张三(park)#7"), message);
        assertTrue(message.contains("资源ID: 42"), message);
        assertTrue(message.contains("请求ID: abcd1234"), message);
        assertTrue(message.contains("删除"), message);
    }

    @Test void settlementOperatorAndMissingContextFallBack() throws Throwable {
        UserContext.setCurrentUser(new SettlementAuthUser("acc01", "测试企业", 9L));
        var appender = attachAppender();

        new OperationLogAspect().logOperation(joinPoint(new Object[] {"字符串参数"}));

        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("acc01#9"), message);
        assertTrue(message.contains("资源ID: -"), message);
        assertTrue(message.contains("请求ID: -"), message);
    }

    @Test void failureLogKeepsTheSameContextFields() throws Throwable {
        var point = joinPoint(new Object[] {42L});
        when(point.proceed()).thenThrow(new IllegalStateException("演示失败"));
        var appender = attachAppender();

        assertThrows(IllegalStateException.class, () -> new OperationLogAspect().logOperation(point));

        var last = appender.list.get(appender.list.size() - 1).getFormattedMessage();
        assertTrue(last.contains("anonymous"), last);
        assertTrue(last.contains("资源ID: 42"), last);
        assertTrue(last.contains("演示失败"), last);
    }
}
