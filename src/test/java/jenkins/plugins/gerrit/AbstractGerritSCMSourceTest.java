// Copyright (C) 2025 GerritForge Ltd
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
package jenkins.plugins.gerrit;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.Assert.assertEquals;

import com.github.tomakehurst.wiremock.junit.WireMockRule;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import com.google.gerrit.extensions.common.ChangeInfo;
import hudson.model.TaskListener;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import jenkins.plugins.git.GitSCMBuilder;
import jenkins.scm.api.SCMHead;
import jenkins.scm.impl.mock.MockSCMRevision;
import org.eclipse.jgit.lib.ObjectId;
import org.junit.Rule;
import org.junit.Test;

public class AbstractGerritSCMSourceTest {

  @Rule public WireMockRule wireMock = new WireMockRule(wireMockConfig().dynamicPort());

  @Test
  public void shouldGetChangeInfoFromGerrit() throws Exception {
    stubFor(get("/config/server/version").willReturn(ok(")]}'\n\"3.10.0\"")));
    stubFor(
        get(urlPathEqualTo("/changes/test-project~4321"))
            .willReturn(
                ok(
                    ")]}'\n{\"_number\": 4321, \"project\": \"test-project\", \"topic\": \"wiremock\"}")));
    GerritSCMSource gerritSCMSource =
        new GerritSCMSource("http://localhost:" + wireMock.port() + "/test-project");

    assertEquals("wiremock", gerritSCMSource.getChangeInfo(4321, "test-project").get().topic);
  }

  @Test
  public void providedRefSpecsAreNotRemoved() {

    SCMHead head = new SCMHead("52/47452/3");
    GitSCMBuilder<?> gitSCMBuilder =
        new GitSCMBuilder<>(head, new MockSCMRevision(head, "foo"), "origin", "secret");
    gitSCMBuilder.withRefSpec("foo");

    MyGerritSCMSource gerritSCMSource = new MyGerritSCMSource();
    gerritSCMSource.decorate(gitSCMBuilder);

    List<String> refSpecs = gitSCMBuilder.refSpecs();
    assertEquals(2, refSpecs.size());
    assertEquals("foo", refSpecs.get(0));
    assertEquals("refs/changes/52/47452/3:refs/remotes/origin/52/47452/3", refSpecs.get(1));
  }

  @Test
  public void shouldGetExcludedFilesFromContext() {
    assertEquals(Collections.emptySet(), AbstractGerritSCMSource.excludedFiles("status:open"));
    assertEquals(
        Sets.newHashSet("foo", "bar", "^foobar.*$"),
        AbstractGerritSCMSource.excludedFiles("-file:foo -file:\"bar\" -file:^foobar.*$"));
  }

  @Test
  public void shouldGetExcludedPathsFromContext() {
    assertEquals(Collections.emptySet(), AbstractGerritSCMSource.excludedPaths("status:open"));
    assertEquals(
        Sets.newHashSet("foo", "bar", "^foobar.*$"),
        AbstractGerritSCMSource.excludedPaths("-path:foo -path:\"bar\" -path:^foobar.*$"));
  }

  @Test
  public void shouldFilterExcludedFilesAndPathsByName() {
    Stream<String> filesStream =
        Stream.of("path/to/dir/foo", "bar", "path/another/dir/bar", "another/file");
    Stream<String> filteredFiles =
        AbstractGerritSCMSource.filterMatchingExcludedFilesAndPaths(
            Sets.newHashSet("foo"), Sets.newHashSet("bar"), filesStream);
    assertEquals(
        Lists.newArrayList("path/to/dir/foo", "bar"), filteredFiles.collect(Collectors.toList()));
  }

  @Test
  public void shouldFilterExcludedFilesAndPathsByRegex() {
    Stream<String> filesStream = Stream.of("path/to/file", "foobar", "another/text");
    Stream<String> filteredFiles =
        AbstractGerritSCMSource.filterMatchingExcludedFilesAndPaths(
            Sets.newHashSet("^.*/file$"), Sets.newHashSet("^.*bar.*$"), filesStream);
    assertEquals(
        Lists.newArrayList("path/to/file", "foobar"), filteredFiles.collect(Collectors.toList()));
  }

  @Test
  public void shouldSkipCachedChangeRefsThatAreNoLongerOpen() {
    ObjectId master = ObjectId.fromString("1111111111111111111111111111111111111111");
    ObjectId openPatchSet = ObjectId.fromString("2222222222222222222222222222222222222222");
    ObjectId stalePatchSet = ObjectId.fromString("3333333333333333333333333333333333333333");
    Map<String, ObjectId> gitRefs = new HashMap<>();
    gitRefs.put("origin/master", master);
    gitRefs.put("origin/45/12345/1", openPatchSet);
    // still in the local cache, but the change is no longer returned by the open changes query
    gitRefs.put("origin/46/12346/1", stalePatchSet);
    ChangeInfo openChange = new ChangeInfo();
    openChange.branch = "master";
    Map<String, ChangeInfo> openChanges =
        Collections.singletonMap("refs/changes/45/12345/1", openChange);

    Map<String, ObjectId> filteredRefs =
        new MyGerritSCMSource()
            .filterRemoteReferences(
                null,
                null,
                gitRefs,
                Collections.emptySet(),
                Collections.emptySet(),
                openChanges,
                TaskListener.NULL);

    Map<String, ObjectId> expected = new HashMap<>();
    expected.put("refs/heads/master", master);
    expected.put("refs/changes/45/12345/1", openPatchSet);
    assertEquals(expected, filteredRefs);
  }

  private static class MyGerritSCMSource extends AbstractGerritSCMSource {

    @Override
    public String getCredentialsId() {
      throw new UnsupportedOperationException();
    }

    @Override
    public String getRemote() {
      throw new UnsupportedOperationException();
    }
  }
}
