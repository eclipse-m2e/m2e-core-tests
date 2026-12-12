/*******************************************************************************
 * Copyright (c) 2020, 2026 Till Brychcy
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *      Till Brychcy - initial API and implementation
 *******************************************************************************/

package org.eclipse.m2e.tests.launch;

import static org.eclipse.m2e.tests.common.MavenProjectHelpers.importProject;
import static org.eclipse.m2e.tests.common.MavenProjectHelpers.importProjects;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationType;
import org.eclipse.jdt.launching.IJavaLaunchConfigurationConstants;
import org.eclipse.jdt.launching.IRuntimeClasspathEntry;

import org.eclipse.m2e.actions.MavenLaunchConstants;
import org.eclipse.m2e.core.project.ResolverConfiguration;
import org.eclipse.m2e.jdt.internal.launch.MavenRuntimeClasspathProvider;
import org.eclipse.m2e.tests.common.MavenProjectTest;


@MavenProjectTest
public class MavenRuntimeClasspathProviderTest {

  static Stream<Arguments> junit5Dependencies() {
    return Stream.of(//
        Arguments.of("551298_add_junit5_deps_aggregator", List.of(//
            "junit-jupiter-5.4.2.jar", //
            "junit-jupiter-api-5.4.2.jar", //
            "apiguardian-api-1.0.0.jar", //
            "opentest4j-1.1.1.jar", //
            "junit-platform-commons-1.4.2.jar", //
            "junit-jupiter-params-5.4.2.jar", //
            "junit-jupiter-engine-5.4.2.jar", //
            "junit-platform-engine-1.4.2.jar", //
            "junit-platform-launcher-1.4.2.jar")),
        Arguments.of("551298_add_junit5_deps_apionly", List.of(//
            "junit-jupiter-api-5.4.2.jar", //
            "apiguardian-api-1.0.0.jar", //
            "opentest4j-1.1.1.jar", //
            "junit-platform-commons-1.4.2.jar", //
            "junit-platform-launcher-1.4.2.jar", //
            "junit-platform-engine-1.4.2.jar", //
            "junit-jupiter-engine-5.4.2.jar")),
        Arguments.of("551298_add_junit5_deps_apionly_disabled", List.of(//
            "junit-jupiter-api-5.4.2.jar", //
            "apiguardian-api-1.0.0.jar", //
            "opentest4j-1.1.1.jar", //
            "junit-platform-commons-1.4.2.jar")),
        Arguments.of("551298_add_junit5_deps_withengine", List.of(//
            "junit-jupiter-engine-5.4.2.jar", //
            "apiguardian-api-1.0.0.jar", //
            "junit-platform-engine-1.4.2.jar", //
            "opentest4j-1.1.1.jar", //
            "junit-platform-commons-1.4.2.jar", //
            "junit-jupiter-api-5.4.2.jar", //
            "junit-platform-launcher-1.4.2.jar")),
        Arguments.of("551298_add_junit5_deps_withlauncher", List.of(//
            "junit-platform-launcher-1.4.2.jar", //
            "apiguardian-api-1.0.0.jar", //
            "junit-platform-engine-1.4.2.jar", //
            "junit-jupiter-api-5.4.2.jar", //
            "opentest4j-1.1.1.jar", //
            "junit-platform-commons-1.4.2.jar", //
            "junit-jupiter-engine-5.4.2.jar")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("junit5Dependencies")
  public void testAddJUnit5Dependencies(String projectName, List<String> expectedJars) throws Exception {
    importProject("projects/" + projectName + "/pom.xml");
    ILaunchConfiguration configuration = getLaunchConfiguration("projects/" + projectName,
        MavenRuntimeClasspathProvider.JDT_JUNIT_TEST);
    configuration.getAttributes().put("org.eclipse.jdt.junit.TEST_KIND", "org.eclipse.jdt.junit.loader.junit5");
    configuration.getAttributes().put(IJavaLaunchConfigurationConstants.ATTR_PROJECT_NAME, projectName);
    MavenRuntimeClasspathProvider mavenRuntimeClasspathProvider = new MavenRuntimeClasspathProvider();
    IRuntimeClasspathEntry[] unresolved = mavenRuntimeClasspathProvider.computeUnresolvedClasspath(configuration);
    IRuntimeClasspathEntry[] resolveClasspath = mavenRuntimeClasspathProvider.resolveClasspath(unresolved,
        configuration);
    assertResolveClasspathEndsWithJars(resolveClasspath, expectedJars);
  }

  @Test
  public void testClasspathScopeRuntime() throws Exception {
    runClasspathScopeTest(
        "projects/548948_test_scope_jdt_setting", new String[] {"pom.xml",
            "project-with-launch-configs/pom.xml",
            "project-with-shared-runtime-code/pom.xml",
            "project-with-shared-test-code/pom.xml"},
        "project-with-launch-configs", true, "/project-with-launch-configs/target/classes",
        "/project-with-shared-runtime-code/target/classes");
  }

  @Test
  public void testClasspathScopeTest() throws Exception {
    runClasspathScopeTest(
        "projects/548948_test_scope_jdt_setting", new String[] {"pom.xml",
            "project-with-launch-configs/pom.xml",
            "project-with-shared-runtime-code/pom.xml",
            "project-with-shared-test-code/pom.xml"},
        "project-with-launch-configs", false, "/project-with-launch-configs/target/test-classes",
        "/project-with-launch-configs/target/classes", "/project-with-shared-runtime-code/target/classes",
        "/project-with-shared-test-code/target/classes");
  }

  private void runClasspathScopeTest(String baseDir, String[] pomNames,
      String subModuleWithLaunch,
      boolean useRuntimeScope,
      String... expectedBinFolders)
      throws Exception {
    importProjects(baseDir, pomNames, new ResolverConfiguration());
    ILaunchConfiguration configuration = getLaunchConfiguration(baseDir + "/" + subModuleWithLaunch,
        MavenRuntimeClasspathProvider.JDT_JAVA_APPLICATION);
    configuration.getAttributes().put(IJavaLaunchConfigurationConstants.ATTR_PROJECT_NAME,
        subModuleWithLaunch);
    configuration.getAttributes().put(IJavaLaunchConfigurationConstants.ATTR_EXCLUDE_TEST_CODE, useRuntimeScope);
    MavenRuntimeClasspathProvider mavenRuntimeClasspathProvider = new MavenRuntimeClasspathProvider();
    IRuntimeClasspathEntry[] unresolved = mavenRuntimeClasspathProvider.computeUnresolvedClasspath(configuration);
    IRuntimeClasspathEntry[] resolvedClasspath = mavenRuntimeClasspathProvider.resolveClasspath(unresolved,
        configuration);
    assertResolveClasspathEndsWithFolders(resolvedClasspath, expectedBinFolders);
  }

  /**
   * @param classpathEntries array of classpath entries to check
   * @param expectedBinFolders list of binary folders we expect to find
   */
  private void assertResolveClasspathEndsWithFolders(
      IRuntimeClasspathEntry[] classpathEntries,
      String[] expectedBinFolders) {
    int delta = classpathEntries.length - expectedBinFolders.length;
    assertTrue(delta >= 0);
    for(int j = 0; j < expectedBinFolders.length; j++ ) {
      String location = classpathEntries[j + delta].getLocation();
      String binFolder = expectedBinFolders[j].replace('/', File.separatorChar);
      assertTrue(location.endsWith(binFolder), "got " + location + " but expected something ending with " + binFolder);
    }
  }

  private void assertResolveClasspathEndsWithJars(IRuntimeClasspathEntry[] resolveClasspath, List<String> jars) {
    int i;
    // start looking after classes directory;
    for(i = resolveClasspath.length; i > 0; i-- ) {
      if(resolveClasspath[i - 1].getLocation().endsWith("classes")) {
        break;
      }
    }
    for(int j = 0; j < Math.min(jars.size(), resolveClasspath.length - i); j++ ) {
      String location = resolveClasspath[j + i].getLocation();
      String jar = jars.get(j);
      assertTrue(location.endsWith(jar), "got " + location + " but expected something ending with " + jar);
    }
    assertEquals(jars.size(), resolveClasspath.length - i);
  }

  private ILaunchConfiguration getLaunchConfiguration(String pomDirectory, String type) throws CoreException {
    File file = new File(pomDirectory);
    String absPomDir = file.getAbsolutePath();
    Map<String, Object> attributes = new HashMap<>();
    attributes.put(MavenLaunchConstants.ATTR_POM_DIR, absPomDir);
    ILaunchConfigurationType launchConfigurationType = Mockito.mock(ILaunchConfigurationType.class);
    Mockito.when(launchConfigurationType.getAttribute("id")).thenReturn(type);
    return MavenLaunchDelegateTest.mockLaunchConfiguration(attributes, launchConfigurationType);
  }
}
