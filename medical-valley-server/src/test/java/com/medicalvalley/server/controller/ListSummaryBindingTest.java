package com.medicalvalley.server.controller;

import com.medicalvalley.server.mapper.ListSummaryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.UserContext;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 使用真实Controller源码且刻意不保留参数名，验证IDE编译差异不破坏路径绑定。 */
class ListSummaryBindingTest {
    @TempDir Path output;
    @AfterEach void clear() { UserContext.clear(); }

    @Test void normalBuildRetainsParameterNamesForOtherImplicitMvcBindings() {
        for (var method : RepairController.class.getDeclaredMethods()) {
            for (var parameter : method.getParameters()) {
                if (parameter.isAnnotationPresent(org.springframework.web.bind.annotation.RequestParam.class)
                        || parameter.isAnnotationPresent(org.springframework.web.bind.annotation.PathVariable.class)) {
                    assertTrue(parameter.isNamePresent(), method.getName() + "缺少-parameters元数据");
                }
            }
        }
    }

    @Test void summaryBindsResourceWithoutCompilerParameterMetadata() throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "需要JDK运行此回归");
        int result = compiler.run(null, null, null, "-proc:none", "-g:none",
            "-classpath", System.getProperty("java.class.path"), "-d", output.toString(),
            "src/main/java/com/medicalvalley/server/controller/ListSummaryController.java");
        assertEquals(0, result);
        String name = ListSummaryController.class.getName();
        try (var loader = new URLClassLoader(new URL[]{output.toUri().toURL()}, getClass().getClassLoader()) {
            @Override protected Class<?> loadClass(String className, boolean resolve) throws ClassNotFoundException {
                if (!className.equals(name) && !className.startsWith(name + "$"))
                    return super.loadClass(className, resolve);
                synchronized (getClassLoadingLock(className)) {
                    Class<?> type = findLoadedClass(className);
                    if (type == null) type = findClass(className);
                    if (resolve) resolveClass(type);
                    return type;
                }
            }
        }) {
            var type = loader.loadClass(name);
            assertFalse(type.getMethod("summary", String.class).getParameters()[0].isNamePresent());
            var mapper = mock(ListSummaryMapper.class);
            when(mapper.totals("repair")).thenReturn(new ListSummaryMapper.Totals(7, BigDecimal.ZERO, 0, 0));
            when(mapper.buckets("repair", "status")).thenReturn(List.of(new ListSummaryMapper.Bucket("pending", 7)));
            when(mapper.buckets("repair", "type")).thenReturn(List.of());
            Object controller = type.getConstructor(ListSummaryMapper.class).newInstance(mapper);
            var mvc = MockMvcBuilders.standaloneSetup(controller).build();
            UserContext.setCurrentUser(new AuthUser("物业", "property", 1L));
            mvc.perform(get("/api/list-summary/repair"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(7))
                .andExpect(jsonPath("$.data.byStatus.pending").value(7));
            verify(mapper).totals("repair");
        }
    }
}
