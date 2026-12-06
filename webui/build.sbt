name := """RoCaWeb User Interface"""
organization := "com.rocaweb"

version := "1.0.0-SNAPSHOT"

lazy val root = (project in file(".")).enablePlugins(PlayScala)

// Keep the staged artifact/launcher names stable for docker/webui (see build.sh).
packageName := "rocaweb-web-user-interface"
executableScriptName := "rocaweb-web-user-interface"

// Scala 3.3 LTS (roadmap Phase 2).
scalaVersion := "3.3.9"

scalacOptions ++= Seq("-deprecation", "-feature", "-unchecked")

resolvers += "Local Maven" at Path.userHome.asFile.toURI.toURL + ".m2/repository"

// commons/learning are consumed from the local Maven repository. Coursier
// (sbt's default since 1.3) does not fall back to Maven Central for artifacts
// whose POMs exist in that file:// repo, so keep the Ivy resolver here.
useCoursier := false

libraryDependencies += guice
libraryDependencies += ws
libraryDependencies += "org.scalatestplus.play" %% "scalatestplus-play" % "7.0.2" % Test
libraryDependencies += "com.rocaweb" % "commons" % "1.0.0-SNAPSHOT"
libraryDependencies += "com.rocaweb" % "learning" % "1.0.0-SNAPSHOT"
libraryDependencies += "com.google.code.gson" % "gson" % "2.13.2"
