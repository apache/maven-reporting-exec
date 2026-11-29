/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.reporting.exec;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.apache.maven.execution.DefaultMavenExecutionResult;
import org.apache.maven.execution.MavenExecutionRequest;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.lifecycle.DefaultLifecycles;
import org.apache.maven.lifecycle.Lifecycle;
import org.apache.maven.lifecycle.LifecycleExecutor;
import org.apache.maven.lifecycle.MavenExecutionPlan;
import org.apache.maven.lifecycle.internal.ExecutionPlanItem;
import org.apache.maven.model.Model;
import org.apache.maven.plugin.MavenPluginManager;
import org.apache.maven.plugin.MojoExecution;
import org.apache.maven.plugin.descriptor.MojoDescriptor;
import org.apache.maven.plugin.descriptor.PluginDescriptor;
import org.apache.maven.plugin.version.PluginVersionResolver;
import org.apache.maven.project.MavenProject;
import org.codehaus.plexus.logging.Logger;
import org.codehaus.plexus.logging.console.ConsoleLogger;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForkedExecutionDeduplicationTest {

    private static final String PROJECT_KEY = "it:forked-lifecycle:1.0-SNAPSHOT";

    @Test
    void forkAlreadyExecutedByAnotherReportIsSkipped() {
        MavenSession session = session(Collections.singletonList("site"));
        DefaultMavenReportExecutor executor = executor(null);

        MojoExecution first = mojoExecution("resources", "default-resources");
        MojoExecution second = mojoExecution("resources", "default-resources");

        assertTrue(executor.filterForkedExecutions(session, first));
        assertEquals(1, first.getForkedExecutions().get(PROJECT_KEY).size());

        assertFalse(executor.filterForkedExecutions(session, second));
        assertTrue(second.getForkedExecutions().isEmpty());
    }

    @Test
    void distinctForksAreStillExecuted() {
        MavenSession session = session(Collections.singletonList("site"));
        DefaultMavenReportExecutor executor = executor(null);

        assertTrue(executor.filterForkedExecutions(session, mojoExecution("resources", "default-resources")));
        assertTrue(executor.filterForkedExecutions(session, mojoExecution("compile", "default-compile")));
    }

    @Test
    void mojosFromMainBuildPlanAreNotForkedAgain() {
        MojoExecution planned = mojoExecution("resources", "default-resources");
        MavenExecutionPlan plan = planWith(planned);
        MavenSession session = session(Arrays.asList("clean", "test", "site"));

        assertFalse(executor(plan).filterForkedExecutions(session, mojoExecution("resources", "default-resources")));
    }

    @Test
    void noSeedingWhenSiteGoalIsNotInTheGoals() {
        MojoExecution planned = mojoExecution("resources", "default-resources");
        MavenExecutionPlan plan = planWith(planned);
        MavenSession session = session(Arrays.asList("clean", "test"));

        assertTrue(executor(plan).filterForkedExecutions(session, mojoExecution("resources", "default-resources")));
    }

    private static MavenExecutionPlan planWith(MojoExecution execution) {
        List<ExecutionPlanItem> items =
                ExecutionPlanItem.createExecutionPlanItems(project(), Collections.singletonList(execution));
        Map<String, Lifecycle> lifecyclesById = new HashMap<>();
        for (String id : Arrays.asList("clean", "default", "site")) {
            lifecyclesById.put(id, new Lifecycle(id, Collections.emptyList(), Collections.emptyMap()));
        }
        DefaultLifecycles lifecycles =
                new DefaultLifecycles(lifecyclesById, new ConsoleLogger(Logger.LEVEL_INFO, "test"));
        return new MavenExecutionPlan(items, lifecycles);
    }

    private static MavenSession session(List<String> goals) {
        MavenExecutionRequest request = new DefaultMavenExecutionRequest().setGoals(goals);
        MavenSession session = new MavenSession(
                null, new DefaultRepositorySystemSession(), request, new DefaultMavenExecutionResult());
        session.setCurrentProject(project());
        return session;
    }

    private static MavenProject project() {
        Model model = new Model();
        model.setGroupId("it");
        model.setArtifactId("forked-lifecycle");
        model.setVersion("1.0-SNAPSHOT");
        model.setPackaging("jar");
        return new MavenProject(model);
    }

    private static MojoExecution mojoExecution(String goal, String executionId) {
        PluginDescriptor pluginDescriptor = new PluginDescriptor();
        pluginDescriptor.setGroupId("org.apache.maven.plugins");
        pluginDescriptor.setArtifactId("maven-resources-plugin");
        pluginDescriptor.setVersion("3.3.1");
        MojoDescriptor descriptor = new MojoDescriptor();
        descriptor.setPluginDescriptor(pluginDescriptor);
        descriptor.setGoal(goal);
        MojoExecution execution = new MojoExecution(descriptor, executionId);
        execution.setForkedExecutions(
                PROJECT_KEY, Collections.singletonList(new MojoExecution(descriptor, executionId)));
        return execution;
    }

    private static DefaultMavenReportExecutor executor(MavenExecutionPlan plan) {
        LifecycleExecutor lifecycleExecutor = new LifecycleExecutorStub(plan);
        MavenPluginManager pluginManager = stub(MavenPluginManager.class);
        PluginVersionResolver pluginVersionResolver = stub(PluginVersionResolver.class);
        MavenPluginManagerHelper pluginManagerHelper = new MavenPluginManagerHelper() {
            @Override
            public org.apache.maven.plugin.descriptor.PluginDescriptor getPluginDescriptor(
                    org.apache.maven.model.Plugin plugin, MavenSession session) {
                throw new UnsupportedOperationException();
            }

            @Override
            public void setupPluginRealm(
                    org.apache.maven.plugin.descriptor.PluginDescriptor pluginDescriptor,
                    MavenSession session,
                    ClassLoader parent,
                    List<String> imports,
                    List<String> excludeArtifactIds) {
                throw new UnsupportedOperationException();
            }
        };
        return new DefaultMavenReportExecutor(
                pluginManager, pluginManagerHelper, lifecycleExecutor, pluginVersionResolver);
    }

    private static <T> T stub(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            throw new UnsupportedOperationException();
        }));
    }

    private static class LifecycleExecutorStub implements LifecycleExecutor {
        private final MavenExecutionPlan plan;

        LifecycleExecutorStub(MavenExecutionPlan plan) {
            this.plan = plan;
        }

        @Override
        public Set<org.apache.maven.model.Plugin> getPluginsBoundByDefaultToAllLifecycles(String packaging) {
            throw new UnsupportedOperationException();
        }

        @Override
        public MavenExecutionPlan calculateExecutionPlan(MavenSession session, String... tasks) {
            return plan;
        }

        @Override
        public MavenExecutionPlan calculateExecutionPlan(MavenSession session, boolean setup, String... tasks) {
            return plan;
        }

        @Override
        public void execute(MavenSession session) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void calculateForkedExecutions(MojoExecution mojoExecution, MavenSession session) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<MavenProject> executeForkedExecutions(MojoExecution mojoExecution, MavenSession session) {
            throw new UnsupportedOperationException();
        }
    }
}
