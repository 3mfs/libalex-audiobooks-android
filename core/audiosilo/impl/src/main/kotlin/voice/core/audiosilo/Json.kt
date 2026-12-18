package voice.core.audiosilo

import kotlinx.serialization.json.Json

internal val audioSiloJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
}
