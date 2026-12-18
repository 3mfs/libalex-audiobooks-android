plugins {
  id("voice.feature")
}

dependencies {
  implementation(projects.core.audiosilo.api)
  implementation(projects.core.data.api)

  implementation(libs.navigation3.ui)
}
