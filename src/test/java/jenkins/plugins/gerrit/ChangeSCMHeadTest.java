// Copyright (C) 2026 Réda Housni Alaoui <reda-alaoui@hey.com>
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

import static org.assertj.core.api.Assertions.assertThat;

import hudson.util.XStream2;
import java.util.AbstractMap;
import java.util.Collections;
import org.eclipse.jgit.lib.ObjectId;
import org.junit.Test;

public class ChangeSCMHeadTest {

  @Test
  public void targetIsTheBranchTheChangeWillBeMergedInto() {
    ChangeSCMHead head =
        new ChangeSCMHead(
            new AbstractMap.SimpleEntry<>("refs/changes/45/12345/3", ObjectId.zeroId()),
            "45/12345/3",
            "stable-3.9",
            Collections.<String>emptySet());

    assertThat(head.getTarget().getName()).isEqualTo("stable-3.9");
  }

  @Test
  public void headSavedWithoutTargetBranchTargetsItsOwnName() {
    XStream2 xStream = new XStream2();
    String savedHead =
        xStream
            .toXML(
                new ChangeSCMHead(
                    new AbstractMap.SimpleEntry<>("refs/changes/45/12345/3", ObjectId.zeroId()),
                    "45/12345/3",
                    "stable-3.9",
                    Collections.<String>emptySet()))
            .replaceAll("\\s*<targetBranch>stable-3.9</targetBranch>", "");

    ChangeSCMHead head = (ChangeSCMHead) xStream.fromXML(savedHead);

    assertThat(head.getTarget().getName()).isEqualTo("45/12345/3");
  }
}
