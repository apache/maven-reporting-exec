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

import java.util.ArrayList;
import java.util.List;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.project.MavenProject;
import org.codehaus.plexus.configuration.xml.XmlPlexusConfiguration;
import org.codehaus.plexus.util.xml.Xpp3Dom;

/**
 * Bean which contains necessary informations to build {@link MavenReportExecution} with {@link MavenReportExecutor}:
 * the intent is to store some informations regarding the current Maven execution.
 *
 * @author Olivier Lamy
 */
public class MavenReportExecutorRequest {

    private MavenSession mavenSession;

    private String executionId;

    private MavenProject project;

    private ReportPlugin[] reportPlugins;

    public MavenSession getMavenSession() {
        return mavenSession;
    }

    public void setMavenSession(MavenSession mavenSession) {
        this.mavenSession = mavenSession;
    }

    public String getExecutionId() {
        return executionId;
    }

    public void setExecutionId(String executionId) {
        this.executionId = executionId;
    }

    public MavenProject getProject() {
        return project;
    }

    public void setProject(MavenProject project) {
        this.project = project;
    }

    /**
     * @deprecated Since 2.1.0, use {@link #setReportPlugins(org.apache.maven.model.ReportPlugin[])} instead: the
     *     internal {@link ReportPlugin} type is package-private, so callers outside this package cannot use the
     *     plugins returned here. This accessor will become package-private in the next major version.
     */
    @Deprecated
    public ReportPlugin[] getReportPlugins() {
        return reportPlugins;
    }

    /**
     * @deprecated Since 2.1.0, use {@link #setReportPlugins(org.apache.maven.model.ReportPlugin[])} instead: the
     *     internal {@link ReportPlugin} type is package-private, so callers outside this package cannot create the
     *     argument. This setter will become package-private in the next major version.
     */
    @Deprecated
    public void setReportPlugins(ReportPlugin[] reportPlugins) {
        this.reportPlugins = reportPlugins;
    }

    /**
     * Set the report plugin directly from <code>${project.reporting.plugins}</code> parameter value.
     *
     * @param reportPlugins the report plugins from <code>&lt;reporting&gt;</code> section
     * @since 1.4
     */
    public void setReportPlugins(org.apache.maven.model.ReportPlugin[] reportPlugins) {
        List<ReportPlugin> converted = new ArrayList<>();
        for (org.apache.maven.model.ReportPlugin r : reportPlugins) {
            ReportPlugin p = new ReportPlugin();
            p.setGroupId(r.getGroupId());
            p.setArtifactId(r.getArtifactId());
            p.setVersion(r.getVersion());
            if (r.getConfiguration() != null) {
                p.setConfiguration(new XmlPlexusConfiguration((Xpp3Dom) r.getConfiguration()));
            }

            List<ReportSet> prs = new ArrayList<>();
            for (org.apache.maven.model.ReportSet rs : r.getReportSets()) {
                ReportSet ps = new ReportSet();
                ps.setId(rs.getId());
                ps.setReports(new ArrayList<>(rs.getReports()));
                if (rs.getConfiguration() != null) {
                    ps.setConfiguration(new XmlPlexusConfiguration((Xpp3Dom) rs.getConfiguration()));
                }
                prs.add(ps);
            }
            p.setReportSets(prs);

            converted.add(p);
        }
        setReportPlugins(converted.toArray(new ReportPlugin[0]));
    }
}
