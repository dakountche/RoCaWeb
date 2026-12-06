package com.rocaweb.ui.controllers

import org.scalatestplus.play._
import org.scalatestplus.play.guice._
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.test._
import play.api.test.Helpers._
import play.api.test.CSRFTokenHelper._

/**
 * Smoke tests for the main pages. Written before the Play 3 / Scala 3
 * migration (roadmap Phase 2) as a regression baseline; they use only APIs
 * that are stable across scalatestplus-play 3.x and 7.x.
 */
class ApplicationSpec extends PlaySpec with GuiceOneAppPerSuite {

  override def fakeApplication() = GuiceApplicationBuilder().build()

  private val pages = Seq(
    "/",
    "/dashboard",
    "/data",
    "/learning",
    "/profile",
    "/agent",
    "/user",
    "/configuration",
    "/help"
  )

  "HomeController" should {
    pages.foreach { path =>
      s"render $path" in {
        val result = route(app, FakeRequest(GET, path)).get
        status(result) mustBe OK
        contentType(result) mustBe Some("text/html")
      }
    }
  }

  "PDMLCrud" should {
    "list input files as JSON" in {
      val result = route(app, FakeRequest(GET, "/data/input/file")).get
      status(result) mustBe OK
      contentType(result) mustBe Some("application/json")
    }
  }

  "Learning" should {
    "list jobs as JSON" in {
      val result = route(app, FakeRequest(GET, "/learning/jobs")).get
      status(result) mustBe OK
    }
  }

  "Preprocess" should {
    "list clusterized data as JSON" in {
      val result = route(app, FakeRequest(GET, "/data/clusterized")).get
      status(result) mustBe OK
      contentType(result) mustBe Some("application/json")
    }
  }

  "Profile" should {
    "list profiles as JSON" in {
      val result = route(app, FakeRequest(GET, "/profiles")).get
      status(result) mustBe OK
      contentType(result) mustBe Some("application/json")
    }
  }

  "CSRF protection" should {
    "reject state-changing requests without a token" in {
      // A Cookie header is required to trigger Play's CSRF check
      // (protectHeaders): real browser requests always carry cookies.
      val request = FakeRequest(POST, "/data/input/remove")
        .withFormUrlEncodedBody("file" -> "x")
        .withHeaders("Cookie" -> "PLAY_CSRF_TOKEN=invalid")
      val result = route(app, request).get
      status(result) mustBe FORBIDDEN
    }
    "accept state-changing requests with a valid token" in {
      val request = CSRFTokenHelper.addCSRFToken(FakeRequest(POST, "/data/input/remove").withFormUrlEncodedBody("file" -> "x"))
      val result = route(app, request).get
      status(result) mustBe OK
    }
  }
}
