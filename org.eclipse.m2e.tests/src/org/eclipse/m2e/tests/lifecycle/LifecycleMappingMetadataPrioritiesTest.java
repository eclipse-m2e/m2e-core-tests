
package org.eclipse.m2e.tests.lifecycle;

import static org.eclipse.m2e.tests.common.LifecycleMappingHelpers.importMavenProject;
import static org.eclipse.m2e.tests.common.LifecycleMappingHelpers.loadLifecycleMappingMetadataSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;

import org.eclipse.m2e.core.internal.IMavenConstants;
import org.eclipse.m2e.core.internal.lifecyclemapping.LifecycleMappingFactory;
import org.eclipse.m2e.core.internal.lifecyclemapping.model.LifecycleMappingMetadataSource;
import org.eclipse.m2e.core.project.IMavenProjectFacade;
import org.eclipse.m2e.core.project.configurator.ILifecycleMapping;
import org.eclipse.m2e.tests.common.MavenProjectTest;
import org.eclipse.m2e.tests.common.RequireMavenExecutionContext;
import org.eclipse.m2e.tests.common.WorkspaceHelpers;
import org.eclipse.m2e.tests.configurators.TestLifecycleMapping;


@MavenProjectTest
@RequireMavenExecutionContext
public class LifecycleMappingMetadataPrioritiesTest {

  /**
   * Tests which lifecycle mapping wins, by checking the error marker for the mapping id it declares:
   * <ul>
   * <li>testDefaultMetadataSource: declared in the default lifecycle mapping metadata</li>
   * <li>testReferencedFromPom: a metadata source referenced from the pom has priority over an eclipse extension</li>
   * <li>testEmbeddedInPom: a mapping embedded in the pom has priority over a metadata source referenced from the
   * pom</li>
   * </ul>
   */
  @ParameterizedTest(name = "{0}")
  @CsvSource({ //
      "testDefaultMetadataSource, missing default lifecycle mapping id for test-packaging-empty", //
      "testReferencedFromPom, no such lifecycle mapping for test-packaging-for-eclipse-extension - referenced from pom", //
      "testEmbeddedInPom, no such lifecycle mapping for test-packaging-for-eclipse-extension - embedded in pom"})
  public void testMissingLifecycleMapping(String projectFolder, String lifecycleMappingId) throws Exception {
    LifecycleMappingMetadataSource defaultMetadata = loadLifecycleMappingMetadataSource("projects/lifecyclemapping/lifecycleMappingMetadata/LifecycleMappingMetadataPrioritiesTest/defaultMetadata.xml");
    LifecycleMappingFactory.setDefaultLifecycleMappingMetadataSource(defaultMetadata);

    IMavenProjectFacade facade = importMavenProject(
        "projects/lifecyclemapping/lifecycleMappingMetadata/LifecycleMappingMetadataPrioritiesTest",
        projectFolder + "/pom.xml");
    assertNotNull(facade, "Expected not null MavenProjectFacade");
    IProject project = facade.getProject();
    List<IMarker> errorMarkers = WorkspaceHelpers.findErrorMarkers(project);
    assertNotNull(errorMarkers);
    assertEquals(1, errorMarkers.size(), WorkspaceHelpers.toString(errorMarkers));

    String expectedErrorMessage = "Lifecycle mapping \"" + lifecycleMappingId + "\" is not available. To enable full functionality, install the lifecycle mapping and run Maven->Update Project Configuration.";
    IMarker marker = WorkspaceHelpers.assertErrorMarker(IMavenConstants.MARKER_LIFECYCLEMAPPING_ID,
        expectedErrorMessage, 7 /*lineNumber*/, project);
    WorkspaceHelpers.assertLifecycleIdErrorMarkerAttributes(marker, lifecycleMappingId);
  }

  // Tests that a lifecycle mapping declared in an eclipse extension has priority over default lifecycle mapping metadata
  @Test
  public void testEclipseExtension() throws Exception {
    LifecycleMappingMetadataSource defaultMetadata = loadLifecycleMappingMetadataSource("projects/lifecyclemapping/lifecycleMappingMetadata/LifecycleMappingMetadataPrioritiesTest/defaultMetadata.xml");
    LifecycleMappingFactory.setDefaultLifecycleMappingMetadataSource(defaultMetadata);

    IMavenProjectFacade facade = importMavenProject(
        "projects/lifecyclemapping/lifecycleMappingMetadata/LifecycleMappingMetadataPrioritiesTest",
        "testEclipseExtension/pom.xml");
    assertNotNull(facade, "Expected not null MavenProjectFacade");
    IProject project = facade.getProject();
    WorkspaceHelpers.assertNoErrors(project);

    ILifecycleMapping lifecycleMapping = LifecycleMappingFactory.getLifecycleMapping(facade);
    assertNotNull(lifecycleMapping);
    assertInstanceOf(TestLifecycleMapping.class, lifecycleMapping, lifecycleMapping.getClass().getCanonicalName());
  }

  @Test
  public void testParent() throws Exception {
    IMavenProjectFacade facade = importMavenProject(
        "projects/lifecyclemapping/lifecycleMappingMetadata/LifecycleMappingMetadataPrioritiesTest",
        "testParent/pom.xml");
    assertNotNull(facade, "Expected not null MavenProjectFacade");
    IProject project = facade.getProject();
    WorkspaceHelpers.assertNoErrors(project);

    facade = importMavenProject(
        "projects/lifecyclemapping/lifecycleMappingMetadata/LifecycleMappingMetadataPrioritiesTest",
        "testParent/useParent/pom.xml");
    assertNotNull(facade, "Expected not null MavenProjectFacade");
    project = facade.getProject();
    List<IMarker> errorMarkers = WorkspaceHelpers.findErrorMarkers(project);
    assertNotNull(errorMarkers);
    assertEquals(1, errorMarkers.size(), WorkspaceHelpers.toString(errorMarkers));
    String expectedErrorMessage = "Lifecycle mapping \"no such lifecycle mapping for test-packaging-a - parent\" is not available. To enable full functionality, install the lifecycle mapping and run Maven->Update Project Configuration.";
    IMarker marker = WorkspaceHelpers.assertErrorMarker(IMavenConstants.MARKER_LIFECYCLEMAPPING_ID,
        expectedErrorMessage, 12 /*lineNumber*/, project);
    WorkspaceHelpers.assertLifecycleIdErrorMarkerAttributes(marker,
        "no such lifecycle mapping for test-packaging-a - parent");

    facade = importMavenProject(
        "projects/lifecyclemapping/lifecycleMappingMetadata/LifecycleMappingMetadataPrioritiesTest",
        "testParent/overrideParent/pom.xml");
    assertNotNull(facade, "Expected not null MavenProjectFacade");
    project = facade.getProject();
    errorMarkers = WorkspaceHelpers.findErrorMarkers(project);
    assertNotNull(errorMarkers);
    assertEquals(1, errorMarkers.size(), WorkspaceHelpers.toString(errorMarkers));
    expectedErrorMessage = "Lifecycle mapping \"no such lifecycle mapping for test-packaging-a - override\" is not available. To enable full functionality, install the lifecycle mapping and run Maven->Update Project Configuration.";
    marker = WorkspaceHelpers.assertErrorMarker(IMavenConstants.MARKER_LIFECYCLEMAPPING_ID, expectedErrorMessage,
        12 /*lineNumber*/, project);
    WorkspaceHelpers.assertLifecycleIdErrorMarkerAttributes(marker,
        "no such lifecycle mapping for test-packaging-a - override");
  }

}
