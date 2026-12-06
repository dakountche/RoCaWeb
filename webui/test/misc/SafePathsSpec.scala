package com.rocaweb.ui.misc

import com.rocaweb.ui.exceptions.MalformedParameterException
import org.scalatestplus.play._

class SafePathsSpec extends PlaySpec {

  "SafePaths.requireFileName" should {
    "accept plain file names" in {
      SafePaths.requireFileName("capture.pdml") mustBe "capture.pdml"
    }
    "reject relative traversal" in {
      a[MalformedParameterException] mustBe thrownBy { SafePaths.requireFileName("../secret") }
    }
    "reject nested traversal" in {
      a[MalformedParameterException] mustBe thrownBy { SafePaths.requireFileName("a/../../secret") }
    }
    "reject absolute paths" in {
      a[MalformedParameterException] mustBe thrownBy { SafePaths.requireFileName("/etc/passwd") }
    }
    "reject empty names" in {
      a[MalformedParameterException] mustBe thrownBy { SafePaths.requireFileName("") }
    }
  }

  "SafePaths.requireSafeRelative" should {
    "accept tree paths" in {
      SafePaths.requireSafeRelative("/localhost/search/GET/q") mustBe "/localhost/search/GET/q"
    }
    "reject parent segments" in {
      a[MalformedParameterException] mustBe thrownBy { SafePaths.requireSafeRelative("/a/../../etc") }
    }
  }
}
