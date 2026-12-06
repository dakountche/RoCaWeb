package com.rocaweb.ui.misc

import java.nio.file.Paths

import org.scalatestplus.play._

/**
 * Regression tests for the hardened PDML upload validation (roadmap Phase 2).
 * Before the fix, validation failures were swallowed and every file was
 * accepted as PDML.
 */
class PDMLTinyCheckerSpec extends PlaySpec {

  private def resource(name: String): String =
    Paths.get("test", "resources", name).toAbsolutePath.toString

  "PDMLTinyChecker" should {
    "accept a valid PDML file" in {
      PDMLTinyChecker.isPDML(resource("valid.pdml")) mustBe true
    }
    "reject a non-PDML file" in {
      PDMLTinyChecker.isPDML(resource("invalid.pdml")) mustBe false
    }
    "reject a missing file" in {
      PDMLTinyChecker.isPDML(resource("does-not-exist.pdml")) mustBe false
    }
    "reject an XXE payload" in {
      PDMLTinyChecker.isPDML(resource("xxe.pdml")) mustBe false
    }
  }
}
