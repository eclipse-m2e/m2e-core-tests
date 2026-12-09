/********************************************************************************
 * Copyright (c) 2026, 2026 Daniel Schmid and others
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *   dan1st - initial API and implementation
 ********************************************************************************/

package org.eclipse.m2e.tests.internal.embedder;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Before;
import org.junit.Test;

import org.eclipse.m2e.core.MavenPlugin;
import org.eclipse.m2e.core.embedder.IMaven;
import org.eclipse.m2e.core.embedder.IMavenConfiguration;
import org.eclipse.m2e.core.internal.MavenPluginActivator;
import org.eclipse.m2e.core.internal.embedder.PlexusContainerManager;


// https://github.com/eclipse-m2e/m2e-core/issues/2319
public class PlexusContainerManagerDeadlockTest {

  private String userSettingsFile;

  @Before
  public void setUp() {
    userSettingsFile = MavenPluginActivator.getDefault().getMavenConfiguration().getUserSettingsFile();
  }

  @Test
  public void testMultipleTimes() throws Exception {
    for(int i = 0; i < 200; i++ ) {
      testDeadlock();
    }
  }

//  @Test
  public void testDeadlock() throws Exception {
    String basedir = "projects/gh2319-hasExtensionXML";
    IMaven maven = MavenPlugin.getMaven();
    PlexusContainerManager manager = maven.lookup(PlexusContainerManager.class);
    IMavenConfiguration mavenConfig = MavenPluginActivator.getDefault().getMavenConfiguration();

    Path settingsFile = Files.createTempFile("settings", ".xml");
    Files.copy(Path.of(basedir).resolve("settings.xml"), settingsFile, StandardCopyOption.REPLACE_EXISTING);

    AtomicReference<Exception> failure = new AtomicReference<>();

    Thread threadWithBasedir = new Thread(() -> {
      try {
        manager.aquire(new File(basedir));
      } catch(Exception ex) {
        failure.set(ex);
      }
    });

    Thread threadWithoutBasedir = new Thread(() -> {
      try {
        mavenConfig.setUserSettingsFile(settingsFile.toAbsolutePath().toString());
        maven.getSettings();
      } catch(Exception ex) {
        failure.set(ex);
      }
    });
    threadWithBasedir.setDaemon(true);
    threadWithoutBasedir.setDaemon(true);

    threadWithBasedir.start();
    threadWithoutBasedir.start();

    assertThreadCompletes(threadWithBasedir);
    assertThreadCompletes(threadWithoutBasedir);

    // restore old settings file
    // We can't do this in a try-finally block or @After method because it would be affected by the deadlock
    MavenPluginActivator.getDefault().getMavenConfiguration().setUserSettingsFile(userSettingsFile);

    assertNull(failure.get());
  }

  private void assertThreadCompletes(Thread threadWithBasedir) throws InterruptedException {
    boolean completed = threadWithBasedir.join(Duration.ofSeconds(5));
    if(!completed) {
      // create thread dump
      ThreadMXBean mxBean = ManagementFactory.getThreadMXBean();
      ThreadInfo[] threadInfos = mxBean.getThreadInfo(mxBean.getAllThreadIds(), 300);
      StringBuilder sb = new StringBuilder();
      for(ThreadInfo threadInfo : threadInfos) {
        sb.append(threadInfo.toString());
      }
      // In case the deadlock causes the test suite to hang (or other issues), print diagnostic information
      System.err.println(getClass().getName() + " detected deadlock.");
      System.err.println(sb);
      fail("Deadlock detected! The threads did not finish in the expected time.\n" + sb);
    }
  }
}
