package com.rocaweb.ui.models

import com.rocaweb.ui.exceptions.MalformedParameterException
import org.scalatestplus.play._
import org.scalatestplus.play.guice._
import play.api.inject.guice.GuiceApplicationBuilder

/**
 * Security regression tests for the PDML download endpoint (roadmap Phase 2:
 * harden upload/download path handling).
 */
class PDMLCrudModelSpec extends PlaySpec with GuiceOneAppPerSuite {

  override def fakeApplication() = GuiceApplicationBuilder().build()

  private def model = app.injector.instanceOf[PDMLCrudModel]

  "PDMLCrudModel.get" should {
    "reject relative path traversal" in {
      a[MalformedParameterException] mustBe thrownBy {
        model.get("../secret.pdml")
      }
    }
    "reject nested path traversal" in {
      a[MalformedParameterException] mustBe thrownBy {
        model.get("../../etc/passwd")
      }
    }
    "reject absolute paths" in {
      a[MalformedParameterException] mustBe thrownBy {
        model.get("/etc/passwd")
      }
    }
    "reject missing files" in {
      an[Exception] mustBe thrownBy {
        model.get("does-not-exist.pdml")
      }
    }
  }

  "PDMLCrudModel.removeInput" should {
    "reject path traversal" in {
      a[MalformedParameterException] mustBe thrownBy {
        model.removeInput("../../etc/passwd")
      }
    }
  }
}
