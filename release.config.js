// The copy is for the second release asset below: @semantic-release/github uploads a file
// only once, however many assets name it, so the fixed name needs a file of its own.
let publishCmd = `
docker build -t "$IMAGE_NAME:\${nextRelease.version}" -t "$IMAGE_NAME:latest" .
docker push --all-tags "$IMAGE_NAME"
cp target/nanopub-*-jar-with-dependencies.jar target/nanopub.jar
`
let config = require("semantic-release-preconfigured-conventional-commits");
config.tagFormat = "nanopub-${version}"
config.branches = ["release"]
config.plugins.push(
  [
    "@terrestris/maven-semantic-release",
    {
      "mavenTarget": "deploy",
      "settingsPath": "./settings.xml",
      "updateSnapshotVersion": true,
      "mvnw": true
    }
  ],
  [
    "@semantic-release/exec",
    {
      "publishCmd": publishCmd
    }
  ],
  [
    "@semantic-release/github",
    {
      "assets": [
        {
          "path": "target/nanopub-*-jar-with-dependencies.jar",
          "label": "JAR for CLI usage (v${nextRelease.version})"
        },
        // The same file under a name that stays the same, so that
        // .../releases/latest/download/nanopub.jar always gives the latest release.
        {
          "path": "target/nanopub.jar",
          "name": "nanopub.jar",
          "label": "JAR for CLI usage, under a name that stays the same"
        },
      ]
    }
  ],
  "@semantic-release/git"
)
module.exports = config