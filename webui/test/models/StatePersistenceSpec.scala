package com.rocaweb.ui.models

import java.nio.file.{Files, Paths}

import org.scalatestplus.play._
import org.scalatestplus.play.guice._
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json

import com.rocaweb.commons.fs.FSManager

/**
 * Durability regressions: profiles and jobs must survive a restart (they are
 * persisted as JSON in the working directory).
 */
class StatePersistenceSpec extends PlaySpec with GuiceOneAppPerSuite {

  override def fakeApplication() = GuiceApplicationBuilder().build()

  "ProfileModel" should {
    "persist added profiles and reload them as stored contracts" in {
      val dir = Files.createTempDirectory("rocaweb-profiles").toString
      val root = FSManager.resolve("file://" + dir + "/tree")
      FSManager.createFolder("file://" + dir + "/tree")

      ProfileModel.init(dir)
      ProfileModel.addProfile("persist-test", List(new StoredContract(root.getURL.toString, "SecRule ARGS:x \"@rx ok\" \"id:999\"")))

      val store = Paths.get(dir, "profiles.json")
      Files.exists(store) mustBe true
      val json = Json.parse(Files.readAllBytes(store))
      val entry = (json \ "persist-test").as[Map[String, String]]
      entry("rule") must include("id:999")

      // A stored contract re-resolves its tree and returns the stored rule.
      val reloaded = new StoredContract(entry("rootUrl"), entry("rule"))
      reloaded.generateRule() must include("id:999")
      reloaded.getFileObject must not be null
    }
  }

  "LearningModel" should {
    "persist job state transitions" in {
      val model = app.injector.instanceOf[LearningModel]
      val id = model.addNewJob("amaa", "input", "/node")
      model.getListJob() must include("running")

      model.finishJob(id)
      val store = Paths.get("/tmp/rocaweb", "jobs.json")
      Files.exists(store) mustBe true
      val json = Json.parse(Files.readAllBytes(store))
      (json \ id \ "status").as[String] mustBe "finish"

      model.deleteJob(id)
    }
  }
}
