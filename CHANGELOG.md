## [1.111.1](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.111.0...nanopub-1.111.1) (2027-01-02)

### Bug Fixes

* **fetch:** request only public web addresses where a URL comes from data ([72b4431](https://github.com/Nanopublication/nanopub-java/commit/72b44315764681dcad8e2f4f18a5dcca3ed69af2))
* **html:** write a link only for a URI with an allowed scheme ([31206ad](https://github.com/Nanopublication/nanopub-java/commit/31206ad7b5a5e1fe696352b966a288e6d6df7e0a))

### General maintenance

* **release:** attach the CLI jar under both names again ([048fcc7](https://github.com/Nanopublication/nanopub-java/commit/048fcc7593b039e9836dcec1af369264b8c38552))
* setting next snapshot version [skip ci] ([2e079c4](https://github.com/Nanopublication/nanopub-java/commit/2e079c4f1a2393fb4b129b10f260fb0e7b645d5e))

## [1.111.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.110.0...nanopub-1.111.0) (2027-01-01)

### Features

* **sign:** retire DSA for signing ([b42a71b](https://github.com/Nanopublication/nanopub-java/commit/b42a71b93c396f60999dc847c264fd6dea827c88))

### Bug Fixes

* **query:** refuse a value for an IRI placeholder that is not an IRI ([9c2c2f0](https://github.com/Nanopublication/nanopub-java/commit/9c2c2f0a6a1970a591e18586b085d3a2c264de68))
* **sign:** accept a signature literal in one form only ([5ae0aaf](https://github.com/Nanopublication/nanopub-java/commit/5ae0aafa61cc2bc95cd94b392db57cb50d1d6803))

### General maintenance

* setting next snapshot version ([4b9a72b](https://github.com/Nanopublication/nanopub-java/commit/4b9a72b433bdad0f37e73505a8329fdbc503b09b))

## [1.110.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.109.0...nanopub-1.110.0) (2026-12-24)

### Features

* **query:** add QueryRequest, to run a query as np query does ([ead298d](https://github.com/Nanopublication/nanopub-java/commit/ead298dd9a586d77249d6834018aec7707d07cd4))
* **sign:** load the key that the profile names in TransformContext.makeDefault ([9b6081d](https://github.com/Nanopublication/nanopub-java/commit/9b6081d088e32cd44b717089bb6ed2ea62f9540c))
* **templates:** add resolvers for nanopublications at hand and in files ([5bb5e5d](https://github.com/Nanopublication/nanopub-java/commit/5bb5e5d94c54c0ddf659ab16ba2ec282c5f24203))
* **templates:** let TemplateFiller take the short names of a request ([44a5a4e](https://github.com/Nanopublication/nanopub-java/commit/44a5a4e3a211149213f5dbffad20e87963e4062d))

### Dependency updates

* **deps:** update dependency mkdocstrings-python to v2 ([40a748a](https://github.com/Nanopublication/nanopub-java/commit/40a748a284cb7ff25bada4291d835303b808f2dd))
* **deps:** update dependency semantic-release-preconfigured-conventional-commits to v1.1.167 ([88ede6f](https://github.com/Nanopublication/nanopub-java/commit/88ede6fc0ea402aecf177fc037d091b75abc2c2c))
* **deps:** update dependency semantic-release-preconfigured-conventional-commits to v1.1.168 ([35c4ca0](https://github.com/Nanopublication/nanopub-java/commit/35c4ca02dd6d5a6522bb80c45833a9dd1dc8f8bd))

### Bug Fixes

* **query:** look up a short name on the default query services if the test one does not know it ([a0d9726](https://github.com/Nanopublication/nanopub-java/commit/a0d9726dce4004cbc7eb43af4548ac252bd3681b))

### Documentation

* **java:** show what the commands do, with the Java API ([94db67c](https://github.com/Nanopublication/nanopub-java/commit/94db67cce665f02b9c3ec14016f5b40629b8488a))

### Build and continuous integration

* **deps:** update dependency node to v26.15.1 ([d0de785](https://github.com/Nanopublication/nanopub-java/commit/d0de785850ef84edf992ca43154f888b444702ed))
* **docs:** pin Python 3.14 with a .python-version file ([c9d999f](https://github.com/Nanopublication/nanopub-java/commit/c9d999f56565c53d60ed88e12a79a4a5cc7cf28e))
* **docs:** replace Poetry with uv ([73354e2](https://github.com/Nanopublication/nanopub-java/commit/73354e27a9d6bfddd04b9f45e4bacd7482a27f48))
* **docs:** require Python 3.14 to lock mkdocstrings-python 2 ([0cc35ca](https://github.com/Nanopublication/nanopub-java/commit/0cc35ca9bffc9fc7cadf99f4f9b68be2bb0bf25e))

### General maintenance

* **release:** attach the CLI jar also under the fixed name nanopub.jar ([44e3e3e](https://github.com/Nanopublication/nanopub-java/commit/44e3e3e8237383493a525c19af766e8bdbab089d))
* setting next snapshot version [skip ci] ([b8e7504](https://github.com/Nanopublication/nanopub-java/commit/b8e750472a87b44f5a518fb7296be6270e8f11c9))

## [1.109.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.108.0...nanopub-1.109.0) (2026-12-18)

### Features

* **cli:** let a named query take the imported space, and report a missing parameter ([f2b7a74](https://github.com/Nanopublication/nanopub-java/commit/f2b7a744a07b712237c91344d22f3458b1d1e87e))
* **cli:** say what a short name of a query stands for only with -v ([b3bb042](https://github.com/Nanopublication/nanopub-java/commit/b3bb042e89b0aba7576062ac5d2f57a34d0b0266))

### General maintenance

* setting next snapshot version [skip ci] ([c6ee7ce](https://github.com/Nanopublication/nanopub-java/commit/c6ee7cee91774dc3244f3efa8142e5f3db7e3637))

## [1.108.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.107.1...nanopub-1.108.0) (2026-12-18)

### Features

* **cli:** name a template or a query by a short name that a space gives it ([dc16ebc](https://github.com/Nanopublication/nanopub-java/commit/dc16ebc362c0dbd17e3133d87aaf899c87bdf412)), closes [#283](https://github.com/Nanopublication/nanopub-java/issues/283)
* **cli:** print the URI of a nanopub that fill signs or publish sends ([e020ca9](https://github.com/Nanopublication/nanopub-java/commit/e020ca972a6b838e50175c1798c3f75e9b01dd39)), closes [#281](https://github.com/Nanopublication/nanopub-java/issues/281)

### General maintenance

* setting next snapshot version [skip ci] ([ad92902](https://github.com/Nanopublication/nanopub-java/commit/ad9290216f9a8a6613260634280507fd77105d65))

## [1.107.1](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.107.0...nanopub-1.107.1) (2026-12-17)

### Bug Fixes

* **templates:** match a relation placeholder without taking a later statement's triple ([884675d](https://github.com/Nanopublication/nanopub-java/commit/884675d084c063e00f557c29db55cc40f5b68454)), closes [#278](https://github.com/Nanopublication/nanopub-java/issues/278)

### General maintenance

* setting next snapshot version [skip ci] ([7c6364d](https://github.com/Nanopublication/nanopub-java/commit/7c6364de75d14291703b730896b0fc34581eaa3f))

## [1.107.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.106.0...nanopub-1.107.0) (2026-12-16)

### Features

* **query:** ask the test query service with --test ([e3da2fa](https://github.com/Nanopublication/nanopub-java/commit/e3da2fae584d7ddca75244adebb4caa36f6978a8))

### General maintenance

* setting next snapshot version [skip ci] ([c1434e4](https://github.com/Nanopublication/nanopub-java/commit/c1434e4900eaa74c9e4bdbcf91713ec57702edb2))

## [1.106.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.105.0...nanopub-1.106.0) (2026-12-16)

### Features

* **cli:** name the test registry with --test ([c2823eb](https://github.com/Nanopublication/nanopub-java/commit/c2823ebf48231b29d9e06e81f639f367d293d66b))

### General maintenance

* setting next snapshot version [skip ci] ([d071292](https://github.com/Nanopublication/nanopub-java/commit/d071292caaa14f98e859dfb1b5b3c5abd852fab4))

## [1.105.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.104.0...nanopub-1.105.0) (2026-12-16)

### Features

* **aida:** give the IRI of an AIDA sentence, in fill and as np aida ([0ca648d](https://github.com/Nanopublication/nanopub-java/commit/0ca648dda20edbe7403c7655022bfb44ad64ab42))
* **fill:** sign the nanopublications with --sign ([17b4914](https://github.com/Nanopublication/nanopub-java/commit/17b4914b95aaffc518ba125759746551a32fc4fa))
* **mkkeys:** write a profile file with -s ([4a5f7ed](https://github.com/Nanopublication/nanopub-java/commit/4a5f7eded0fed4acf39c69b510559cb5d0bb6dfc))

### Dependency updates

* **core-deps:** update dependency jakarta.xml.bind:jakarta.xml.bind-api to v4.0.6 ([632d760](https://github.com/Nanopublication/nanopub-java/commit/632d760d1a0ebceab5b99c4b87910a222aa956c8))
* **core-deps:** update dependency org.mongodb:mongodb-driver-sync to v5.17.0 ([31c6390](https://github.com/Nanopublication/nanopub-java/commit/31c63906a643dd23d7ca8bff91f8694dcf7fc880))

### Build and continuous integration

* **deps:** update dependency node to v26.15.0 ([871028b](https://github.com/Nanopublication/nanopub-java/commit/871028b1f60c04731b146562b09b66aeb44a9d04))

### General maintenance

* setting next snapshot version [skip ci] ([bb74499](https://github.com/Nanopublication/nanopub-java/commit/bb74499f9c3cb79d561c7a85450823dfce4c7d44))

## [1.104.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.103.0...nanopub-1.104.0) (2026-12-11)

### Features

* **templates:** let a literal placeholder take several datatypes ([73da118](https://github.com/Nanopublication/nanopub-java/commit/73da118bf1e3cf9faff44473d5117e895770c10b))

### Bug Fixes

* **cli:** print the lists of commands to standard output ([c0e9cc0](https://github.com/Nanopublication/nanopub-java/commit/c0e9cc053bd98297c977ad9f1ade1c2e42f3b547))

### Documentation

* **cli:** correct the new version step, and name the instance settings ([7f23b10](https://github.com/Nanopublication/nanopub-java/commit/7f23b105b07753d9b6d42cc44794f84284d5cc36)), closes [#257](https://github.com/Nanopublication/nanopub-java/issues/257)

### Performance improvements

* **templates:** undo trial bindings without copying them, and no regex in transform ([b3c00ee](https://github.com/Nanopublication/nanopub-java/commit/b3c00ee08030508e1d7d9533657bd6388336e39d))

### General maintenance

* setting next snapshot version [skip ci] ([dc88f0e](https://github.com/Nanopublication/nanopub-java/commit/dc88f0e1892cb2cd2baae3fabfead9a6261a4151))

## [1.103.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.102.1...nanopub-1.103.0) (2026-12-07)

### Features

* **cli:** give every command a --help option ([acadf9a](https://github.com/Nanopublication/nanopub-java/commit/acadf9adb40bf1979c8f72ae2920d51e06708ee2)), closes [#261](https://github.com/Nanopublication/nanopub-java/issues/261)
* **cli:** show log lines only from the level of warnings ([a2cc774](https://github.com/Nanopublication/nanopub-java/commit/a2cc77410fd91b2c8ad6be49defa08e9626cf83e)), closes [#263](https://github.com/Nanopublication/nanopub-java/issues/263)
* **fill:** give the label of a value with param_<name>__label ([a0c118a](https://github.com/Nanopublication/nanopub-java/commit/a0c118a9e8eb71432cb29342d0ca12a9d3128ed1)), closes [#258](https://github.com/Nanopublication/nanopub-java/issues/258)
* **fill:** name registries with -u, and an unpublished source by its file ([b8ea466](https://github.com/Nanopublication/nanopub-java/commit/b8ea466c31609663b47fd6f11c57b6d2146f4ce0)), closes [#259](https://github.com/Nanopublication/nanopub-java/issues/259)
* **fill:** print the parameters of a template with --params-of ([3711a74](https://github.com/Nanopublication/nanopub-java/commit/3711a74f45e8c8ceec378899a1fc145673fcb53e)), closes [#260](https://github.com/Nanopublication/nanopub-java/issues/260)
* **fill:** use the latest version for a version-independent IRI ([d5c591d](https://github.com/Nanopublication/nanopub-java/commit/d5c591d7783dd39c0356d8cdd0a3cfd2eacd4333)), closes [#264](https://github.com/Nanopublication/nanopub-java/issues/264)
* **services:** add GovernedVersions, the version resolution rule ([a0d77cb](https://github.com/Nanopublication/nanopub-java/commit/a0d77cb79678c48f4799a655078a547af5d7f819)), references [knowledgepixels/nanodash#968](https://github.com/knowledgepixels/nanodash/issues/968)

### Dependency updates

* **core-deps:** update dependency org.mongodb:mongodb-driver-sync to v5.15.0 ([13cfdcd](https://github.com/Nanopublication/nanopub-java/commit/13cfdcd17e55d688ff97025c206dcde9b4df47a1))
* **deps:** update dependency mkdocstrings-python to v1.19.0 ([616ac31](https://github.com/Nanopublication/nanopub-java/commit/616ac3174a6528631ff300713bc7b7da921e3bf4))

### Documentation

* **cli:** add a first path from values in JSON to a published nanopublication ([dd7c7ab](https://github.com/Nanopublication/nanopub-java/commit/dd7c7ab289ed3be0f8fa3dff7896593764953179)), closes [#262](https://github.com/Nanopublication/nanopub-java/issues/262)

### Tests

* **deps:** update dependency org.mockito:mockito-core to v5.25.0 ([86250b4](https://github.com/Nanopublication/nanopub-java/commit/86250b41bb9b992f6b1757b10e850d03c398b2c9))

### Build and continuous integration

* **deps:** update actions/setup-node action to v7.2.0 ([53fd619](https://github.com/Nanopublication/nanopub-java/commit/53fd619d0adef99dceffe1e3a5d920eddeaf4347))
* **deps:** update dependency org.codehaus.mojo:build-helper-maven-plugin to v3.9.0 ([ec4b4ef](https://github.com/Nanopublication/nanopub-java/commit/ec4b4ef5ea055b47c376a5bb3b29810aa888f631))

### General maintenance

* setting next snapshot version [skip ci] ([8ac16e2](https://github.com/Nanopublication/nanopub-java/commit/8ac16e252dc21a15184c410e4d29c12170ebdf96))

## [1.102.1](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.102.0...nanopub-1.102.1) (2026-11-30)

### Dependency updates

* **core-deps:** update dependency com.google.guava:guava to v33.8.0 ([347e5fc](https://github.com/Nanopublication/nanopub-java/commit/347e5fcaddefcc13008d18660cfa34788a163022))
* **deps:** require Python 3.10 for the docs and update their vulnerable dependencies ([b54e29d](https://github.com/Nanopublication/nanopub-java/commit/b54e29de9fa4e1769f7a41a57fa414a33a92d675))
* **deps:** update the release tooling to semantic-release 26 on Node 26 ([ae83b42](https://github.com/Nanopublication/nanopub-java/commit/ae83b427060e067f81379effdcfbf59a922d68e6))

### Build and continuous integration

* allow starting a release by hand ([ae2bef5](https://github.com/Nanopublication/nanopub-java/commit/ae2bef53f90ebc57120bfab27a6f16cc6d9a5247))

### General maintenance

* setting next snapshot version [skip ci] ([1bca4b7](https://github.com/Nanopublication/nanopub-java/commit/1bca4b715f72e558d5e102935c56e9fd5e643052))

## [1.102.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.101.0...nanopub-1.102.0) (2026-11-28)

### Features

* **templates:** check a value as it is entered, and give a placeholder's default ([2bc7adc](https://github.com/Nanopublication/nanopub-java/commit/2bc7adc4e93bf85a8794bf3337d35360032176b3)), closes [knowledgepixels/nanodash#936](https://github.com/knowledgepixels/nanodash/issues/936)

### General maintenance

* setting next snapshot version [skip ci] ([38201ea](https://github.com/Nanopublication/nanopub-java/commit/38201ea6e78b6972303487b9e840eb693f222648))

## [1.101.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.100.0...nanopub-1.101.0) (2026-11-28)

### Features

* **templates:** name the dct:isVersionOf target the version-independent IRI ([ae440b6](https://github.com/Nanopublication/nanopub-java/commit/ae440b6204adae95288c9a5c8e2fd1f502fc411e)), closes [knowledgepixels/nanodash#830](https://github.com/knowledgepixels/nanodash/issues/830)

### General maintenance

* setting next snapshot version [skip ci] ([7ddf368](https://github.com/Nanopublication/nanopub-java/commit/7ddf36833ea324a3477f34fa82937d87e592924e))

## [1.100.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.99.0...nanopub-1.100.0) (2026-11-27)

### Features

* **templates:** read a nanopublication for templates the caller picks ([3c94dd8](https://github.com/Nanopublication/nanopub-java/commit/3c94dd8e582972555fb1b2c5d69c662a00d6c6db)), closes [knowledgepixels/nanodash#936](https://github.com/knowledgepixels/nanodash/issues/936)

### General maintenance

* setting next snapshot version [skip ci] ([833f94f](https://github.com/Nanopublication/nanopub-java/commit/833f94f7f583810d528de9ea51ea9e81fa02fc64))

## [1.99.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.98.2...nanopub-1.99.0) (2026-11-27)

### Features

* **templates:** give the filler what a form knows, and the repetition rule ([3962bd2](https://github.com/Nanopublication/nanopub-java/commit/3962bd226a16ea620bb692bf9a613aa58f627ee3)), closes [knowledgepixels/nanodash#936](https://github.com/knowledgepixels/nanodash/issues/936)

### Bug Fixes

* **query:** send a query only once in np query ([94cb7bb](https://github.com/Nanopublication/nanopub-java/commit/94cb7bbb67637e41df6713d89c6f78d829c18f3a))

### General maintenance

* setting next snapshot version [skip ci] ([7030165](https://github.com/Nanopublication/nanopub-java/commit/70301655f681e3e72705f206ef5b3b8dbb77e3d2))

## [1.98.2](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.98.1...nanopub-1.98.2) (2026-11-26)

### Bug Fixes

* **server:** wait for registries that answer 429 Too Many Requests ([3eade11](https://github.com/Nanopublication/nanopub-java/commit/3eade11df478209a7a471d0db3124c191d22bc70))

### General maintenance

* setting next snapshot version [skip ci] ([b6ea3d6](https://github.com/Nanopublication/nanopub-java/commit/b6ea3d6d36453617d7d13278df5ce306f07f6cfa))

## [1.98.1](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.98.0...nanopub-1.98.1) (2026-11-26)

### Bug Fixes

* **templates:** retrieve a template named by its node IRI ([8fde3b9](https://github.com/Nanopublication/nanopub-java/commit/8fde3b972534c3df10a755cc54b4b2832b3b3803))

### General maintenance

* setting next snapshot version [skip ci] ([daf0ab3](https://github.com/Nanopublication/nanopub-java/commit/daf0ab351c1e64e7959fd05673ca7305040b67b8))

## [1.98.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.97.1...nanopub-1.98.0) (2026-11-25)

### Features

* **check:** check a nanopublication against the network ([29f883d](https://github.com/Nanopublication/nanopub-java/commit/29f883d4ea04c9c08e891e2535dd3eb01463ff0b)), closes [#217](https://github.com/Nanopublication/nanopub-java/issues/217)

### Dependency updates

* **deps:** update dependency maven to v3.10.2 ([34f3478](https://github.com/Nanopublication/nanopub-java/commit/34f347815db8b3f14621c548cf97e609960ed58c))

### Build and continuous integration

* **deps:** update dependency node to v24.22.3 ([237d90b](https://github.com/Nanopublication/nanopub-java/commit/237d90b4832a5c3861da4bac4670530e0ccc91d7))

### General maintenance

* setting next snapshot version [skip ci] ([e24d7d4](https://github.com/Nanopublication/nanopub-java/commit/e24d7d4853a0235e8fe042a6df40a73c9ed568cb))

## [1.97.1](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.97.0...nanopub-1.97.1) (2026-11-20)

### Bug Fixes

* **templates:** take the label pattern's names as placeholders ([ea9f8f1](https://github.com/Nanopublication/nanopub-java/commit/ea9f8f134067d50c0238fb464d59b296ebfe66e9)), closes [#225](https://github.com/Nanopublication/nanopub-java/issues/225)

### General maintenance

* setting next snapshot version [skip ci] ([7690697](https://github.com/Nanopublication/nanopub-java/commit/769069776f391b426fbb13ba876d9476dc6146ce))

## [1.97.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.96.0...nanopub-1.97.0) (2026-11-19)

### Features

* **templates:** add BindingContext and PlaceholderMatcher ([91c17e8](https://github.com/Nanopublication/nanopub-java/commit/91c17e8869699bfe9d8d3a53af24bda68cadb207)), closes [#91](https://github.com/Nanopublication/nanopub-java/issues/91) [#216](https://github.com/Nanopublication/nanopub-java/issues/216) [#91](https://github.com/Nanopublication/nanopub-java/issues/91) [#216](https://github.com/Nanopublication/nanopub-java/issues/216)
* **templates:** add template compliance checking ([a657bc8](https://github.com/Nanopublication/nanopub-java/commit/a657bc862dda3f76238282b3c23e09a26c30dd9c)), closes [#91](https://github.com/Nanopublication/nanopub-java/issues/91)
* **templates:** add Template for reading nanopublication templates ([9ba873d](https://github.com/Nanopublication/nanopub-java/commit/9ba873dbd6935d2a11a7b4a8ce5e4e268a0bd710)), closes [#91](https://github.com/Nanopublication/nanopub-java/issues/91) [#91](https://github.com/Nanopublication/nanopub-java/issues/91)
* **templates:** fill a template from values ([70db659](https://github.com/Nanopublication/nanopub-java/commit/70db659de89383df35b1e2abc2c33239aa6218ef)), closes [#216](https://github.com/Nanopublication/nanopub-java/issues/216) [#91](https://github.com/Nanopublication/nanopub-java/issues/91)
* **templates:** print the request of an existing nanopublication ([66d28ca](https://github.com/Nanopublication/nanopub-java/commit/66d28ca982c76f8a50eeefccf9080f7dedd55841)), closes [#216](https://github.com/Nanopublication/nanopub-java/issues/216)
* **vocabulary:** add DatePlaceholder, governedBy and role property terms ([2a522b1](https://github.com/Nanopublication/nanopub-java/commit/2a522b17a46004fcfb6b48a44c5c6ecd9ac3230a)), closes [#91](https://github.com/Nanopublication/nanopub-java/issues/91)

### Dependency updates

* **deps:** update dependency semantic-release-preconfigured-conventional-commits to v1.1.159 ([b3d8506](https://github.com/Nanopublication/nanopub-java/commit/b3d8506043dcff0a8ea9161e504c8f4b4dc5212b))

### Build and continuous integration

* **deps:** update actions/setup-java action to v6.3.0 ([d5691c4](https://github.com/Nanopublication/nanopub-java/commit/d5691c403fc7203c0690a4c58907c2bf64d3c0df))
* **docs:** build the docs with Python 3.14 ([fe2080d](https://github.com/Nanopublication/nanopub-java/commit/fe2080dd846027b7456e665e356f3e8f96b224d7))

### General maintenance

* setting next snapshot version [skip ci] ([08c8626](https://github.com/Nanopublication/nanopub-java/commit/08c862649d67d25fb8e36748a5cef13616c34be2))

## [1.96.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.95.1...nanopub-1.96.0) (2026-11-13)

### Features

* **services:** don't repeat query rounds for failed queries, and pass Retry-After on ([538dd0d](https://github.com/Nanopublication/nanopub-java/commit/538dd0dd0571ca9a593bef017dfbc0982665f25a)), closes [#197](https://github.com/Nanopublication/nanopub-java/issues/197)

### Dependency updates

* **core-deps:** update dependency com.google.guava:guava to v33.7.2 [security] ([3adb7e1](https://github.com/Nanopublication/nanopub-java/commit/3adb7e13ace0578e3391c57e6c5bcb90208c2c85))
* **core-deps:** update dependency org.apache.commons:commons-lang3 to v3.22.0 ([80a5583](https://github.com/Nanopublication/nanopub-java/commit/80a55836955fe2c2b7af78456ccf63d78de34031))
* **deps:** update dependency semantic-release-preconfigured-conventional-commits to v1.1.158 ([687eecd](https://github.com/Nanopublication/nanopub-java/commit/687eecdb586199c3f584498c0a79db8fd85214c1))

### Bug Fixes

* make udtime safe to run in place and write the timestamp in UTC ([3a1e06a](https://github.com/Nanopublication/nanopub-java/commit/3a1e06aa90755a5792e84356d8380174628c19ec))
* **security:** ask only about the signer when checking the signing key ([1182338](https://github.com/Nanopublication/nanopub-java/commit/1182338779238e8a23cbfdc28114ae910ed53dd9)), closes [#206](https://github.com/Nanopublication/nanopub-java/issues/206)
* **services:** health-check a query instance when it is about to be asked ([382d754](https://github.com/Nanopublication/nanopub-java/commit/382d75424cabaa5453169addcad63ea19c08f914)), closes [#208](https://github.com/Nanopublication/nanopub-java/issues/208)
* **services:** keep the tests out of ~/.nanopub/cachedservices ([a0e9111](https://github.com/Nanopublication/nanopub-java/commit/a0e91115ea72d1770406b9f3bff513fe9d7c7d5d)), closes [#208](https://github.com/Nanopublication/nanopub-java/issues/208)
* **services:** walk the service intro collection once and keep what it says ([3ab9108](https://github.com/Nanopublication/nanopub-java/commit/3ab9108f2738ab5bafd85727d3a89f26d2d030da)), closes [#208](https://github.com/Nanopublication/nanopub-java/issues/208)

### Build and continuous integration

* **deps:** update actions/setup-java action to v6.2.0 ([abbfcb6](https://github.com/Nanopublication/nanopub-java/commit/abbfcb60092a77937bc4ce76b3c6c2019274deab))
* **deps:** update dependency org.codehaus.mojo:build-helper-maven-plugin to v3.7.0 ([223a141](https://github.com/Nanopublication/nanopub-java/commit/223a141f987bdf0340984b2331174df47ce97801))
* **deps:** update dependency org.codehaus.mojo:build-helper-maven-plugin to v3.8.0 ([a3f11f0](https://github.com/Nanopublication/nanopub-java/commit/a3f11f0f20ec30ad401dd27d47ec4b63302e724b))
* **deps:** update docker/login-action action to v4.8.0 ([88ea286](https://github.com/Nanopublication/nanopub-java/commit/88ea286b459103f2fe0516e9e7a9792077459dbc))
* **renovate:** rebase PRs only on conflict ([b4a7c33](https://github.com/Nanopublication/nanopub-java/commit/b4a7c33e22f51c49e15b0ac573287cb8909cb4ad))

### General maintenance

* setting next snapshot version [skip ci] ([90892cd](https://github.com/Nanopublication/nanopub-java/commit/90892cd6b6d8caccdd1582d17159b961e30bed4a))

### Refactoring

* keep udtime's timestamp in local time like the rest of the library ([c496f5e](https://github.com/Nanopublication/nanopub-java/commit/c496f5ea93282d3011edc243b761096c92a92531))

## [1.95.1](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.95.0...nanopub-1.95.1) (2026-10-31)

### Dependency updates

* **core-deps:** update dependency com.google.code.gson:gson to v2.15.0 ([090e67d](https://github.com/Nanopublication/nanopub-java/commit/090e67deb704f71fcafd4a13e997b19d2baad9e0))
* **core-deps:** update dependency org.mongodb:mongodb-driver-sync to v5.14.0 ([3290fdb](https://github.com/Nanopublication/nanopub-java/commit/3290fdbeed29fa2bdc25e95ffa1121b84d4a6990))

### Bug Fixes

* **check:** exit non-zero when a check finds invalid input ([a2d31a0](https://github.com/Nanopublication/nanopub-java/commit/a2d31a011842d480eae40a66c06aa1312473ce39)), closes [#188](https://github.com/Nanopublication/nanopub-java/issues/188)
* **cli:** exit non-zero when get, html, shacl, status or tar fail ([4865576](https://github.com/Nanopublication/nanopub-java/commit/48655768f5e7a44f76619855b0f6658761391a91)), closes [#189](https://github.com/Nanopublication/nanopub-java/issues/189) [#191](https://github.com/Nanopublication/nanopub-java/issues/191)

### Build and continuous integration

* **deps:** update actions/setup-python action to v7.1.0 ([3da32d8](https://github.com/Nanopublication/nanopub-java/commit/3da32d8eae4def155357cdf046a0c72a4f828279))
* **deps:** update dependency org.apache.maven.plugins:maven-failsafe-plugin to v3.6.1 ([57303b6](https://github.com/Nanopublication/nanopub-java/commit/57303b64eef19bfa853af99ada009e7b6ea87550))
* **deps:** update dependency org.apache.maven.plugins:maven-surefire-plugin to v3.6.1 ([843d388](https://github.com/Nanopublication/nanopub-java/commit/843d388145dad7ff8886b877b46d037ccfde394e))
* **deps:** update dependency org.jacoco:jacoco-maven-plugin to v0.8.16 ([ef34f7c](https://github.com/Nanopublication/nanopub-java/commit/ef34f7c0fba1fa5046611e171fba6aeefdb21c82))
* **deps:** update docker/login-action action to v4.7.0 ([e14fb74](https://github.com/Nanopublication/nanopub-java/commit/e14fb740a3fa00ca0fd81fb1cd19f12154c73dc4))

### General maintenance

* setting next snapshot version [skip ci] ([7fb16c1](https://github.com/Nanopublication/nanopub-java/commit/7fb16c13a8f12c2c49ceb6af85c2b9bfe85d0af0))

## [1.95.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.94.0...nanopub-1.95.0) (2026-10-23)

### Features

* **deps:** make the MongoDB driver an optional dependency ([211a63c](https://github.com/Nanopublication/nanopub-java/commit/211a63c9375067614d0b9c460a47659f75d2dcd8)), closes [#166](https://github.com/Nanopublication/nanopub-java/issues/166)
* name the parts a nanopublication keeps for itself ([3e60ff5](https://github.com/Nanopublication/nanopub-java/commit/3e60ff52d42129b7ef047c3aa94f945cfa504604))
* **ntemplate:** add the TransientTemplate and NewUriPlaceholder terms ([492896a](https://github.com/Nanopublication/nanopub-java/commit/492896a312e238b06dc5a1c0ec985bf5a46bc83d))
* **security:** check the signing key against the network before signing ([b15a52c](https://github.com/Nanopublication/nanopub-java/commit/b15a52c8f272ce3305bb19b6f462d2de2fdb4653)), closes [#150](https://github.com/Nanopublication/nanopub-java/issues/150) [#150](https://github.com/Nanopublication/nanopub-java/issues/150)
* **security:** count an introduction only when it declares the key that signed it ([80fdc2e](https://github.com/Nanopublication/nanopub-java/commit/80fdc2eca2e974ac97bbe3b84b898603e5149d87))

### Dependency updates

* **core-deps:** update dependency com.google.guava:guava to v33.7.1-jre ([8492c78](https://github.com/Nanopublication/nanopub-java/commit/8492c78a17be5a42d174d6b595c43a397a1a50b9))
* **core-deps:** update dependency org.apache.commons:commons-lang3 to v3.21.0 ([4453a3b](https://github.com/Nanopublication/nanopub-java/commit/4453a3b63b364a41487a22d42f3953591372f17b))
* **core-deps:** update dependency org.jcommander:jcommander to v1.85 ([03c94aa](https://github.com/Nanopublication/nanopub-java/commit/03c94aa599eb9840d85a273128380be25f2dd2ae))
* **core-deps:** update dependency org.jcommander:jcommander to v3 ([1d0026b](https://github.com/Nanopublication/nanopub-java/commit/1d0026b1783167b34d6139b3776da3ff2f035a88))
* **core-deps:** update dependency org.yaml:snakeyaml to v2.7 ([897a148](https://github.com/Nanopublication/nanopub-java/commit/897a148a32202915a1032ca19e88068e45cf73d0))
* **core-deps:** update slf4j monorepo to v2.0.19 ([95913e2](https://github.com/Nanopublication/nanopub-java/commit/95913e2258eb2d56f01116c85f21aabd08ea1a8c))
* **core-deps:** update slf4j monorepo to v2.0.20 ([aafe7fe](https://github.com/Nanopublication/nanopub-java/commit/aafe7fe420075b4885cd1c80729f56ef270eef84))
* **deps:** update dependency maven to v3.10.0 ([878e064](https://github.com/Nanopublication/nanopub-java/commit/878e064dd72a3c73d4f6da6ddfeaa7450bd80d0a))

### Bug Fixes

* **check:** don't crash on blank-node subjects in the assertion ([9daab68](https://github.com/Nanopublication/nanopub-java/commit/9daab685abe2141e92afe2d2e8c18f773ae74cad))
* **publish:** report an incomplete batch and retry a rate-limited registry ([84ab740](https://github.com/Nanopublication/nanopub-java/commit/84ab740a9b8b4071797a4e6b1220a7b91eac8ead)), closes [#176](https://github.com/Nanopublication/nanopub-java/issues/176)
* update the bundled nanopub setting to the current version ([cdb359c](https://github.com/Nanopublication/nanopub-java/commit/cdb359c4a7a3dc741cd6af68e3bfce2da8d5f693))

### Documentation

* **cli:** specify what --strict does on sign and publish ([a05a3b8](https://github.com/Nanopublication/nanopub-java/commit/a05a3b8c022aae2b57881ed82a0a51542a0edf36))

### Tests

* **deps:** update dependency org.mockito:mockito-core to v5.24.0 ([4a31c38](https://github.com/Nanopublication/nanopub-java/commit/4a31c38f1a92f3239f0558a1198beaab1f6c7eab))
* **sign:** answer the network key check locally in SignNanopubTest ([3745605](https://github.com/Nanopublication/nanopub-java/commit/3745605ddd53120495b81753ddf894ed3faca3dc)), closes [#158](https://github.com/Nanopublication/nanopub-java/issues/158)

### Build and continuous integration

* **deps:** update actions/setup-java action to v6.0.1 ([3f47c89](https://github.com/Nanopublication/nanopub-java/commit/3f47c89ee2335575923aa7ec95650a2509c7b721))
* **deps:** update actions/setup-java action to v6.1.0 ([1fd8fd6](https://github.com/Nanopublication/nanopub-java/commit/1fd8fd65f91e03304dee3c04b6d2d296d04ba288))
* **deps:** update actions/setup-node action to v7.1.0 ([fbfc199](https://github.com/Nanopublication/nanopub-java/commit/fbfc1992de66734182eff74177e7731ee8526d9a))
* **deps:** update dependency org.apache.maven.plugins:maven-failsafe-plugin to v3.6.0 ([2b17593](https://github.com/Nanopublication/nanopub-java/commit/2b17593c80d1204cdf434c0015217dab023c4fec))
* **deps:** update dependency org.apache.maven.plugins:maven-surefire-plugin to v3.6.0 ([ebc9f97](https://github.com/Nanopublication/nanopub-java/commit/ebc9f97cde8b803dae1cb69c87f10a51839136f8))
* **deps:** update dependency org.codehaus.mojo:build-helper-maven-plugin to v3.6.2 ([e2d84a4](https://github.com/Nanopublication/nanopub-java/commit/e2d84a4fffd29b5ffaba30ba8c51820cadbb87a5))
* **deps:** update dependency org.sonatype.central:central-publishing-maven-plugin to v0.12.0 ([403e53a](https://github.com/Nanopublication/nanopub-java/commit/403e53a1931e82bf6d896640ddb00186b679ddef))

### General maintenance

* setting next snapshot version [skip ci] ([d13cad3](https://github.com/Nanopublication/nanopub-java/commit/d13cad3454c4977aacafbda60e082df4bf8523b5))

### Refactoring

* read the part names from the constants everywhere ([aa7b605](https://github.com/Nanopublication/nanopub-java/commit/aa7b60545915f42aa83ec8703aac53c26aae83a0))

## [1.94.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.93.0...nanopub-1.94.0) (2026-09-01)

### Features

* **publish:** allow protected nanopubs on local registry instances ([f06396a](https://github.com/Nanopublication/nanopub-java/commit/f06396aaf4698411f7e7dcca7cf02c6b1ab1fbc2)), closes [#143](https://github.com/Nanopublication/nanopub-java/issues/143)
* **registry:** expose isLocalInstance, isTestInstance and registryVersion ([5e78d4b](https://github.com/Nanopublication/nanopub-java/commit/5e78d4bb210d8c0bc54c25faf2e8261be493442e)), closes [#144](https://github.com/Nanopublication/nanopub-java/issues/144)
* reject grlc query nanopublications whose SPARQL doesn't parse ([ca07695](https://github.com/Nanopublication/nanopub-java/commit/ca07695e60ce3f13f5f2a44661d1c288ae7c01b6)), closes [#132](https://github.com/Nanopublication/nanopub-java/issues/132)

### Bug Fixes

* do not create or truncate the sign output file before signing ([e422d56](https://github.com/Nanopublication/nanopub-java/commit/e422d56032f9782c1627fd991adc7ab0e0be824c)), closes [#129](https://github.com/Nanopublication/nanopub-java/issues/129)
* **registry:** let the instance-list override win over the cached list ([9b4ef5b](https://github.com/Nanopublication/nanopub-java/commit/9b4ef5bcf937f031d08247eff58e9bd14c9478e6)), closes [#145](https://github.com/Nanopublication/nanopub-java/issues/145)
* **registry:** name the actual override source in the cache log lines ([207b2a6](https://github.com/Nanopublication/nanopub-java/commit/207b2a6cc10d4d2d080f3f5a204e147c6500896f)), closes [#147](https://github.com/Nanopublication/nanopub-java/issues/147)

### Tests

* **fdo:** make the test keys in a temp dir, not in ~/.nanopub ([e72cec0](https://github.com/Nanopublication/nanopub-java/commit/e72cec0c87a033100ffa0e1d4e2d049e6d504caf)), closes [#140](https://github.com/Nanopublication/nanopub-java/issues/140)

### General maintenance

* setting next snapshot version [skip ci] ([16f103c](https://github.com/Nanopublication/nanopub-java/commit/16f103cd6020e23e703798cd50b35e567f77a26e))

### Refactoring

* **GrlcQueryPattern:** use constant for grlc pattern info URL ([b2b1edc](https://github.com/Nanopublication/nanopub-java/commit/b2b1edcdfc2ae81a93d71e46a1b92366bce78261))

## [1.93.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.92.0...nanopub-1.93.0) (2026-08-27)

### Features

* allow ipfs:, ipns:, did: and at: URIs as subjects and objects ([f312493](https://github.com/Nanopublication/nanopub-java/commit/f312493c37cab0d6d33d88439410eac42fcafbf3)), closes [#138](https://github.com/Nanopublication/nanopub-java/issues/138)

### Bug Fixes

* blacklist http://schema.org/ instead of https://schema.org/ ([8d40caf](https://github.com/Nanopublication/nanopub-java/commit/8d40caf8415856696d3bb524784b09603da4ea26)), closes [#136](https://github.com/Nanopublication/nanopub-java/issues/136)

### Build and continuous integration

* **deps:** update actions/setup-java action to v6 ([06a82a3](https://github.com/Nanopublication/nanopub-java/commit/06a82a33eca2bf6c2d33a56daed171ecf63115d2))

### General maintenance

* setting next snapshot version [skip ci] ([1ab7c5a](https://github.com/Nanopublication/nanopub-java/commit/1ab7c5ada4cf00e677819cfa0e935c60dfa66935))

### Refactoring

* allow the wider scheme set in every position ([97219e1](https://github.com/Nanopublication/nanopub-java/commit/97219e156d71bc4ae8fa117e1b229979b9350943))

## [1.92.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.91.0...nanopub-1.92.0) (2026-08-20)

### Features

* Added size check to NanopubVerifier ([2913132](https://github.com/Nanopublication/nanopub-java/commit/2913132f25c891c109dec438cea6b1c1159fc966))
* Added URI Protocol Check to NanopubVerifier ([71ba8ef](https://github.com/Nanopublication/nanopub-java/commit/71ba8ef2a8321190e050ccce92541cae8501c171))
* Blacklist Check in Verifier ([4daf1db](https://github.com/Nanopublication/nanopub-java/commit/4daf1db1b6cc84d543076ec43cdfbbe9521bac55))
* Try query instances sequentially instead of concurrently ([bbd7944](https://github.com/Nanopublication/nanopub-java/commit/bbd794409fdaf97096fd671569a1936b706ced34)), closes [#130](https://github.com/Nanopublication/nanopub-java/issues/130)
* **verify:** check that literal values are valid for their datatype ([765f409](https://github.com/Nanopublication/nanopub-java/commit/765f409b335f2a34d85a34aac35033709619ce70)), closes [#12](https://github.com/Nanopublication/nanopub-java/issues/12)

### Dependency updates

* **core-deps:** update dependency jakarta.activation:jakarta.activation-api to v2.1.4 ([9ebaf1a](https://github.com/Nanopublication/nanopub-java/commit/9ebaf1a268ef19590966fdc633933ec8969bd915))
* **core-deps:** update dependency org.junit:junit-bom to v6.1.3 ([5ea9086](https://github.com/Nanopublication/nanopub-java/commit/5ea9086579f6663aa15dcb8b0e590f2dbf36607f))
* **deps:** update dependency mkdocs-material to v9.7.7 ([9b4b40a](https://github.com/Nanopublication/nanopub-java/commit/9b4b40a49bd79719d4766cd790445d6fc1be4ac1))

### Bug Fixes

* add warning for ill-typed trusty nanopubs ([999221b](https://github.com/Nanopublication/nanopub-java/commit/999221b1432a9d6bf50db5ef1ad70181f1931589))
* apply temp-URI replacement to the signer IRI ([6770a95](https://github.com/Nanopublication/nanopub-java/commit/6770a958b11c98afe91293e811776eefe9ebeccd)), closes [#127](https://github.com/Nanopublication/nanopub-java/issues/127)
* **fdo:** close the static TransformContext mock after FdoRecordTest ([be666b9](https://github.com/Nanopublication/nanopub-java/commit/be666b997af23efdfaeb151e18e3e100f9631b49))
* **security:** accept PEM-formatted key files in loadKey ([e8b9c0a](https://github.com/Nanopublication/nanopub-java/commit/e8b9c0a231ec16b5f93e2ab71bdcfd917084d395)), closes [PKCS#1](https://github.com/Nanopublication/PKCS/issues/1) [#13](https://github.com/Nanopublication/nanopub-java/issues/13)
* treat ill-typed literals as invalid in plain nanopubs ([8ab55da](https://github.com/Nanopublication/nanopub-java/commit/8ab55dabae9a0ceab1be5d65b21165157b8532f6))
* **vocabulary:** add private constructor to disable vocabulary class instantiation ([fe48f0e](https://github.com/Nanopublication/nanopub-java/commit/fe48f0ec44b4c559775b472019d29996ac2d0946))
* **vocabulary:** update `IS_HASH_OF` with correct term in NPA vocabulary ([0b2dfcc](https://github.com/Nanopublication/nanopub-java/commit/0b2dfcc5706848af772b2140ab214a933d083072))

### Documentation

* **cli:** point the install instructions at the docs site ([a03c0b2](https://github.com/Nanopublication/nanopub-java/commit/a03c0b215be2162c8cecd0ddac3432796d848f2a))
* fix the broken favicon reference ([e3da9d9](https://github.com/Nanopublication/nanopub-java/commit/e3da9d904cdd8d852462b5a2dd8b1a1b64f3e078))
* mention self-signing in the sign -s description ([1b30cd1](https://github.com/Nanopublication/nanopub-java/commit/1b30cd1d279d59f91b5ad8bddc5219778e7fd545))

### Tests

* **check:** add unit test ([772878e](https://github.com/Nanopublication/nanopub-java/commit/772878eb43c066e9bc4de470c53711b4a1a2b16d))
* **cli:** add unit test ([e16ee4b](https://github.com/Nanopublication/nanopub-java/commit/e16ee4bf56eef1fc8984776d4ef650ca8943f9d8))
* **crypto:** add unit test ([e53a878](https://github.com/Nanopublication/nanopub-java/commit/e53a8784b6bf55b7618e335655e27969bce4ebbb))
* **equality:** add unit test ([4b10753](https://github.com/Nanopublication/nanopub-java/commit/4b107530483b0f4a6ec33b0999360b442e133ed9))
* **fixtrusty:** add unit test ([fd516fe](https://github.com/Nanopublication/nanopub-java/commit/fd516fef2c44f6185ba3d8ab99f46c3154b1114a))
* **handlers:** add unit test ([fe5cd66](https://github.com/Nanopublication/nanopub-java/commit/fe5cd66d876d6459871e5ef0ee6c0722a919fd2e))
* **html:** add unit test ([600cd39](https://github.com/Nanopublication/nanopub-java/commit/600cd39481db56316f9e0fce13e821a5c3c900fa))
* **index:** add unit test ([5684398](https://github.com/Nanopublication/nanopub-java/commit/5684398d88f79619325791ef671a2f511e1659d9))
* **intro:** add unit test ([b481d72](https://github.com/Nanopublication/nanopub-java/commit/b481d720fce2a062bb82f7bbe51e8b5c207ee953))
* **jelly-stream:** add unit test ([85550cd](https://github.com/Nanopublication/nanopub-java/commit/85550cdc2c4b88803bdcaaf24c49b6b8ef9e9cd9))
* **jelly:** add unit test ([0d0beec](https://github.com/Nanopublication/nanopub-java/commit/0d0beec69d45220703211b7556a6be9a80447798))
* **mktrusty:** add unit test ([e829b89](https://github.com/Nanopublication/nanopub-java/commit/e829b89778083e8339cd910e7bfe679041ff834d))
* **mock-utils:** serve a response body and content type ([60ce8ba](https://github.com/Nanopublication/nanopub-java/commit/60ce8ba843de9eef977142541a6916d233ee7e5b))
* **Nanopub:** add unit test ([429fecd](https://github.com/Nanopublication/nanopub-java/commit/429fecdfe8c72e3fcdb480e740aa53d324839b67))
* **NanopubAlreadyFinalizedException:** add unit test ([90c2557](https://github.com/Nanopublication/nanopub-java/commit/90c2557b934eb84e52fe42602abe4c58ed5f216d))
* **NanopubCreator:** add unit test ([b5b4ed5](https://github.com/Nanopublication/nanopub-java/commit/b5b4ed5105f28067d05600e14dcbb4c62b4341f6))
* **NanopubImpl:** add unit test ([4b06d64](https://github.com/Nanopublication/nanopub-java/commit/4b06d6437428c50f674e1d718647b9ffa7218747))
* **NanopubProfile:** add unit test ([40584ca](https://github.com/Nanopublication/nanopub-java/commit/40584ca82dbde2ce36b887ee75de96d51ad078b1))
* **NanopubUtils:** add unit test ([8c9d0b2](https://github.com/Nanopublication/nanopub-java/commit/8c9d0b2a365a396b9edb3f2d8f044201bf0f1053))
* **patterns:** add unit test ([47b85ec](https://github.com/Nanopublication/nanopub-java/commit/47b85ec5da59b17b3be087c8e99f5d1fa425f292))
* **query-api:** add unit test ([f40c36a](https://github.com/Nanopublication/nanopub-java/commit/f40c36a4713d212776a9c41c8c2d7b9f218ad530))
* **retraction:** add unit test ([e4b50c8](https://github.com/Nanopublication/nanopub-java/commit/e4b50c890492aaeadb2a3a3616a62ba967b79f52))
* **rocrate:** add unit test ([675024f](https://github.com/Nanopublication/nanopub-java/commit/675024f2bcdad87756075b83d63b2447b83d2c05))
* **service-lookup:** add unit test ([2ae081c](https://github.com/Nanopublication/nanopub-java/commit/2ae081cdf5626f13e978a2dde44240a6c70d27de))
* **signatures:** add unit test ([2d2c8d4](https://github.com/Nanopublication/nanopub-java/commit/2d2c8d4afcd023202cdb3a8060ca9eeecdd42c92))
* **transform:** add unit test ([1672dc7](https://github.com/Nanopublication/nanopub-java/commit/1672dc7483a16aed295c4d146ad9886abe60e357))
* **trig:** add unit test ([a352a9b](https://github.com/Nanopublication/nanopub-java/commit/a352a9b7f093318089d5807d1bcae8bc69358872))
* **trusty:** add unit test ([7ceae6e](https://github.com/Nanopublication/nanopub-java/commit/7ceae6e96b7aa4eff717702bf80df26ff4a8a00b))
* **uri-rewriting:** add unit test ([277f64b](https://github.com/Nanopublication/nanopub-java/commit/277f64b3c04f3af9f0165780f89d746c4138eb09))
* **vocabulary:** add parameterized unit tests for classes ([5abba55](https://github.com/Nanopublication/nanopub-java/commit/5abba55dcc33f6e9f428e85352a1a9cf89a0f538))

### Build and continuous integration

* **deps:** update actions/checkout action to v7 ([4798d7d](https://github.com/Nanopublication/nanopub-java/commit/4798d7d0879788adc14539ab07bc4a3fd183b816))
* **deps:** update actions/setup-java action to v5.7.0 ([a2ee266](https://github.com/Nanopublication/nanopub-java/commit/a2ee266acc0001bd7822e8211096a785a8c6cb54))
* **deps:** update actions/setup-node action to v7 ([1ffa67c](https://github.com/Nanopublication/nanopub-java/commit/1ffa67c95fd4cfe47b7e4f41353539e6035fe8d7))
* **deps:** update actions/setup-python action to v7 ([b3cd9c1](https://github.com/Nanopublication/nanopub-java/commit/b3cd9c1068bb24ac22160d7af34ff3e51a0ddc3d))
* **deps:** update coverallsapp/github-action action to v2.3.8 ([8fe9519](https://github.com/Nanopublication/nanopub-java/commit/8fe951985f35f36a8dc9f8e802371f066ff6dfba))
* **deps:** update dependency org.apache.maven.plugins:maven-failsafe-plugin to v3.5.6 ([18e5e68](https://github.com/Nanopublication/nanopub-java/commit/18e5e6803ff41a7bdc1566ca41b3acd2d2ae5fdd))
* **deps:** update dependency org.apache.maven.plugins:maven-jar-plugin to v3.5.1 ([2d05f23](https://github.com/Nanopublication/nanopub-java/commit/2d05f23e07932faeea97202169252572323a961d))
* **deps:** update dependency org.apache.maven.plugins:maven-surefire-plugin to v3.5.6 ([8997586](https://github.com/Nanopublication/nanopub-java/commit/8997586d1d4b8cfd095a38f29b99401ed1149ea7))
* **deps:** update docker/login-action action to v4 ([07c293f](https://github.com/Nanopublication/nanopub-java/commit/07c293fad33510a43e97c77bfdc88c8f245ad39d))
* **deps:** update lock file ([65ffb4b](https://github.com/Nanopublication/nanopub-java/commit/65ffb4b4b7288b974714ff9a0dffe021c19c28ef))
* **release:** update node to v24.11.1 ([943341d](https://github.com/Nanopublication/nanopub-java/commit/943341ddc66e03296181287ef73c1ea282ba0694))

### General maintenance

* add missing imports after merge ([1f1226b](https://github.com/Nanopublication/nanopub-java/commit/1f1226b2a98d5708cb2aec9c5c586a92557d04ce))
* add new IRIs for language-tagged literals and advanced statements ([24ba999](https://github.com/Nanopublication/nanopub-java/commit/24ba9990b4c97c19b08a9bc5726a1861ff53f7dd))
* **cli:** fetch the CLI jar from Maven Central instead of the GitHub API ([1c9a0cf](https://github.com/Nanopublication/nanopub-java/commit/1c9a0cfee5d0019f59355254e20a43fef04a061e))
* **doc:** Documentation about best practices and verification ([3c8fdad](https://github.com/Nanopublication/nanopub-java/commit/3c8fdad52e582f827723289ec968f58a6206eaf3))
* fix integration test and merge some stuff ([6b272e9](https://github.com/Nanopublication/nanopub-java/commit/6b272e9a46b7cdbc407a9803d5f1be6a148ecd74))
* **jelly:** make the utility classes non-instantiable ([2c3ca48](https://github.com/Nanopublication/nanopub-java/commit/2c3ca48ffdc17508e9dc64d9fc3d82305f35eb28))
* let claude do the rest of the merge ([5c2eec0](https://github.com/Nanopublication/nanopub-java/commit/5c2eec01afbf1a7e402f01d5128bf31ce2c5bcd3))
* **logger:** unify on SLF4J and fix library logging behaviour ([2d6b05d](https://github.com/Nanopublication/nanopub-java/commit/2d6b05d630e07d661985fdec8b36a39de206e55d))
* **renovate:** add config ([5f4b374](https://github.com/Nanopublication/nanopub-java/commit/5f4b3747164942c911a996c82892ff34b497a6a3))
* **renovate:** tag JUnit updates as test(deps) ([1d74a9c](https://github.com/Nanopublication/nanopub-java/commit/1d74a9c05b6129b95349ebee53ba9cd0adf36524))
* setting next snapshot version [skip ci] ([a360c0b](https://github.com/Nanopublication/nanopub-java/commit/a360c0b1b5faf5b18e7914ce1f9fd9033c5f492f))

### Refactoring

* update after merge ([8f791e4](https://github.com/Nanopublication/nanopub-java/commit/8f791e4d3e90b2781d34176c7fe0a9af82e14303))

## [1.91.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.90.0...nanopub-1.91.0) (2026-07-07)

### Features

* cli *check* verifies more issues ([67db829](https://github.com/Nanopublication/nanopub-java/commit/67db8291c585e0d3303e79701d0769b5ca0ccd4e))
* Show nanopub-java version in cli ([e33ff93](https://github.com/Nanopublication/nanopub-java/commit/e33ff935dc85172f6ed73e30ef7a27a97a330227))
* Strict mode for publishing nanopubs ([fda62fb](https://github.com/Nanopublication/nanopub-java/commit/fda62fbfa9fad43e134f4bc244e5961c3b3e7f8a))
* Validate Nanopubs Before Publishing ([0e4d18d](https://github.com/Nanopublication/nanopub-java/commit/0e4d18d6deccf70d64896d645c23775314c38e02))

### Dependency updates

* **core-deps:** replace com.beust:jcommander with relocated org.jcommander:jcommander dependency and update to v1.83 ([be24ca5](https://github.com/Nanopublication/nanopub-java/commit/be24ca51a9da46b851cce08bb6f99a8746b143e0))
* **core-deps:** update jelly-rdf4j.version to v3.7.3 ([e7d079c](https://github.com/Nanopublication/nanopub-java/commit/e7d079cd727f0a512e6e4b1df389aa221f81ff87))
* **core-deps:** update rdf4j.version to v5.3.2 ([6deb00c](https://github.com/Nanopublication/nanopub-java/commit/6deb00cbb4b7ac0c6b7bd32c91e2cec124227b4f))
* **core-deps:** update slf4j.version to v2.0.18 ([eed499e](https://github.com/Nanopublication/nanopub-java/commit/eed499e8275779ce4344e22ff4995bd2b708eba3))
* **deps:** update central-publishing-plugin.version to v0.11.0 ([3381994](https://github.com/Nanopublication/nanopub-java/commit/3381994f159e1081dc7477d386b2e16634588201))
* **deps:** update deps for docs ([98bbdf7](https://github.com/Nanopublication/nanopub-java/commit/98bbdf788406e87107b36d379e801e116e7e202c))
* **deps:** update Maven Wrapper to v3.3.4 and Maven distribution to v3.9.16 ([0db6400](https://github.com/Nanopublication/nanopub-java/commit/0db6400cf395169736818f80998e7d9b91da4b5e))

### Tests

* **deps:** update junit-framework monorepo to v6.1.0 ([a4582f2](https://github.com/Nanopublication/nanopub-java/commit/a4582f234e72d967aeb4d21c346a3a3a05fddb7b))
* **deps:** update junit-jupiter.version to v6.1.1 ([1b3fd4a](https://github.com/Nanopublication/nanopub-java/commit/1b3fd4a218a93a79674fa71199d6091c573308b8))

### Build and continuous integration

* **deps:** lock file maintenance ([dc3191d](https://github.com/Nanopublication/nanopub-java/commit/dc3191d372d59aa4879b0ef0b31ee22d3ff688f1))
* **deps:** update actions/checkout action to v6.0.3 ([2b799c9](https://github.com/Nanopublication/nanopub-java/commit/2b799c946560de09bba7ea5a6f5e877de647c34e))
* **deps:** update actions/setup-java action to v5.2.0 ([a09c19d](https://github.com/Nanopublication/nanopub-java/commit/a09c19d9eaebbe542541c0be2203af41fdbd49cc))
* **deps:** update build-helper-plugin.version to v3.6.1 ([689aef6](https://github.com/Nanopublication/nanopub-java/commit/689aef6381da3ebcf1c62da05745c105f2a00bbf))
* **deps:** update jacoco.version to v0.8.15 ([c52eec1](https://github.com/Nanopublication/nanopub-java/commit/c52eec18890fe168106aebc34daa62f76ed14c41))
* **deps:** update maven-assembly-plugin.version to v3.8.0 ([8c4d2db](https://github.com/Nanopublication/nanopub-java/commit/8c4d2db60ba7ac2a292e41ac9ffb3d318d131ec6))
* **deps:** update maven-dependency-plugin.version to v3.11.0 ([3bf6caa](https://github.com/Nanopublication/nanopub-java/commit/3bf6caa8d3f365f683636c88e8c93aacd2cd4014))
* **deps:** update maven-gpg-plugin.version to v3.2.8 ([b09dc9d](https://github.com/Nanopublication/nanopub-java/commit/b09dc9d361ddd6953f4fbc3f41a5be6d4db83841))
* **deps:** update maven-jar-plugin.version to v3.5.0 ([3c218d5](https://github.com/Nanopublication/nanopub-java/commit/3c218d5c2e0bd3a58728a49be1dd23e474802995))
* **deps:** update maven-javadoc-plugin.version to v3.12.0 ([81d4188](https://github.com/Nanopublication/nanopub-java/commit/81d4188d8a270a442168a8ca7ddb4c8eea4121d1))
* **deps:** update maven-source-plugin.version to v3.4.0 ([bf0e3a8](https://github.com/Nanopublication/nanopub-java/commit/bf0e3a8464d382f98ba7eb9810fce45e151193ac))
* **deps:** update maven.release.plugin.version to v3.3.1 ([f71506f](https://github.com/Nanopublication/nanopub-java/commit/f71506fb35f0715afc52b1600fa1d0a5a28cc327))

### General maintenance

* **doc:** Ad info on how to build cli by yourself ([e4416b2](https://github.com/Nanopublication/nanopub-java/commit/e4416b291ff857bcf0329e40f82cfcc2beac993a))
* **QueryCall:** improve log messages ([d7c7b7f](https://github.com/Nanopublication/nanopub-java/commit/d7c7b7fe82858ef7a590593630515869ac605b14))
* setting next snapshot version [skip ci] ([b675a5e](https://github.com/Nanopublication/nanopub-java/commit/b675a5ecee95c958d65458da0d81f50ea8f30c7d))

## [1.90.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.89.0...nanopub-1.90.0) (2026-05-27)

### Features

* **services:** support _multi_val placeholder suffix in QueryTemplate ([f800782](https://github.com/Nanopublication/nanopub-java/commit/f800782de6dea59f1e05b1db39dc56ca2b9d2eb3))

### Tests

* **services:** cover VALUES-block removal, incl. _multi_val and SPARQL validity ([8800558](https://github.com/Nanopublication/nanopub-java/commit/8800558ef1f2f0d9550e498985c4db2575abb6c7))

### General maintenance

* setting next snapshot version [skip ci] ([72c5b92](https://github.com/Nanopublication/nanopub-java/commit/72c5b92fe35b6535208756a06f5867b0ebfb27b0))

## [1.89.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.88.0...nanopub-1.89.0) (2026-05-24)

### Features

* **services:** add QueryTemplate for grlc-style query nanopubs ([77c6786](https://github.com/Nanopublication/nanopub-java/commit/77c67867a9ba549e2730d521f40a315e59d6175e)), closes [#87](https://github.com/Nanopublication/nanopub-java/issues/87)

### Bug Fixes

* Command 'rocrate' did not handle duplicates correctly ([f41695c](https://github.com/Nanopublication/nanopub-java/commit/f41695c5c355f7273ec663e435beba9a03ed61ea))

### Tests

* **services:** expand QueryTemplate test coverage ([3aa0c96](https://github.com/Nanopublication/nanopub-java/commit/3aa0c96a88c9e3a0498a8120928b50fd3bc432cc))

### General maintenance

* setting next snapshot version [skip ci] ([09575dd](https://github.com/Nanopublication/nanopub-java/commit/09575dd933a31a971657ac3c5c98948a5c33615d))

## [1.88.0](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.87.1...nanopub-1.88.0) (2026-05-11)

### Features

* **server:** discover registry instances from nanopub setting ([1b64ee9](https://github.com/Nanopublication/nanopub-java/commit/1b64ee956a0a87b5da8d02404e5362bb392621e5)), closes [#78](https://github.com/Nanopublication/nanopub-java/issues/78)
* **server:** gate registry instances on Nanopub-Registry-Status ([65337ab](https://github.com/Nanopublication/nanopub-java/commit/65337abcc4d2c0176327274acbbbf1cac2ea8360)), closes [#81](https://github.com/Nanopublication/nanopub-java/issues/81)
* **services:** discover query API instances from nanopub setting ([27cf1e1](https://github.com/Nanopublication/nanopub-java/commit/27cf1e16805c53ae83f85086f78a7e00381d35e9))
* **services:** gate query instances on Nanopub-Query-Status header ([655bfac](https://github.com/Nanopublication/nanopub-java/commit/655bfac29f5ce504000a4f155e6e76a021ee37fd))
* **services:** make query parallel-call count configurable; relax instance threshold ([655e088](https://github.com/Nanopublication/nanopub-java/commit/655e088c849cf434bd629f152b8a0c06f35e3413))

### Dependency updates

* **deps:** bump gson from 2.13.2 to 2.14.0 ([52f1f86](https://github.com/Nanopublication/nanopub-java/commit/52f1f866a0dab5f3e35e5a230d9d903d55e81e36))

### Bug Fixes

* **services:** re-check query instances rejected at startup after cool-down ([04abe04](https://github.com/Nanopublication/nanopub-java/commit/04abe0447dcc51625304e428e1961caf6d290028))

### Build and continuous integration

* **release:** automate master branch update after release ([6eea1b5](https://github.com/Nanopublication/nanopub-java/commit/6eea1b533f8f038d9ec881c9d63ef284eaa53a6a))

### General maintenance

* remove old release notes ([62700f5](https://github.com/Nanopublication/nanopub-java/commit/62700f5cecb8de7f7e96a6246d45fc933cde045d))
* setting next snapshot version [skip ci] ([8035895](https://github.com/Nanopublication/nanopub-java/commit/80358953ddeaf338d71d238058d1190591dee512))

### Refactoring

* **server:** drop coreReady from registry ready-set ([40ef962](https://github.com/Nanopublication/nanopub-java/commit/40ef962654d6f4f0cb2fce7d54eb05c6283ac1a3))

## [1.87.1](https://github.com/Nanopublication/nanopub-java/compare/nanopub-1.87.0...nanopub-1.87.1) (2026-04-24)

### Dependency updates

* **core-deps:** update net.trustyuri:trustyuri dependency to v1.24.1 ([e10a809](https://github.com/Nanopublication/nanopub-java/commit/e10a809dc9f7432b66124fe7a60125775278bb47))
* **deps:** add semantic release ([656ae8e](https://github.com/Nanopublication/nanopub-java/commit/656ae8ef741a7ccab7bb021019cfd6ff79c15fe0))
* **deps:** update JUnit to v6.0.3 and add dependency management for JUnit BOM ([ca8acf3](https://github.com/Nanopublication/nanopub-java/commit/ca8acf36f29043bbe40bb4ecdfb3ce666063fdfb))
* **deps:** update release dependencies ([2a1fa1d](https://github.com/Nanopublication/nanopub-java/commit/2a1fa1df9d8b80baca257afa8f6b0f4dc0dc2dec))

### Documentation

* **cli:** remove unnecessary flags from installation command examples ([3280e3b](https://github.com/Nanopublication/nanopub-java/commit/3280e3bbf6d23a96017dd550db1cdc35413083a5))
* **cli:** update command usage examples and installation instructions ([369ed02](https://github.com/Nanopublication/nanopub-java/commit/369ed02e2e772d71a6a97fd35c50799cf8664971))

### Tests

* refactor assert statements with junit-jupiter assertions ([516b1d5](https://github.com/Nanopublication/nanopub-java/commit/516b1d5c35b882728f81ec86e4d5c124bf9be265))

### Build and continuous integration

* **release:** add workflow for automatic releases ([6951cc5](https://github.com/Nanopublication/nanopub-java/commit/6951cc5673b12d528c5beea269d667f196c48bfe))
* **release:** remove GPG passphrase server configuration from settings ([49e1711](https://github.com/Nanopublication/nanopub-java/commit/49e171164f365e46a0277f858811e6023ac9ef38))
* **release:** update GPG configuration and credentials for CI workflow ([863b1f4](https://github.com/Nanopublication/nanopub-java/commit/863b1f4b8447a96bc12c85fe4713d0653a141613))
* **release:** update Java setup and testing strategy ([5f07a87](https://github.com/Nanopublication/nanopub-java/commit/5f07a87ceca9dd94ca16de2fbe0021122fafa970))

### General maintenance

* add Maven settings for publishing releases ([a233964](https://github.com/Nanopublication/nanopub-java/commit/a233964242af7b7f15dbaa48c4016454977ad0f2))
* **cli:** add CLI installer script for nanopub ([dceda8f](https://github.com/Nanopublication/nanopub-java/commit/dceda8fd2e9dab236ad940937b52b2a825c1d3fe))
* **cli:** update installation scripts for compatibility with Unix and Windows ([aa7d250](https://github.com/Nanopublication/nanopub-java/commit/aa7d2502d30ebaf1732e0721ac3d28ad089e7948))
* **dockerfile:** JAR is now built only once and packed into the Docker image ([29b7b6d](https://github.com/Nanopublication/nanopub-java/commit/29b7b6d0e369d90355b86794957a782b74d4b6cf))
* **docker:** update Dockerfile for versioned builds and use wrapper script ([e6500d1](https://github.com/Nanopublication/nanopub-java/commit/e6500d1ada6130d0b068e493e7362bd245565581))
* **gitignore:** add node_modules directory to ignore list ([60557bf](https://github.com/Nanopublication/nanopub-java/commit/60557bf0f81f6bf8b4b51281a8b6eea3ca74b113))
* refactor dependency versions and add GPG configuration for release ([41a5282](https://github.com/Nanopublication/nanopub-java/commit/41a52821f3b71dfc91c046cd38efae596915766c))
* **release-config:** add JAR file to GitHub release asset for CLI usage ([9977246](https://github.com/Nanopublication/nanopub-java/commit/99772469c2e16f9c0df622a0ad4759464ed5e145))
* **sem-release:** add configuration for Maven and Docker publishing ([7f0b6e4](https://github.com/Nanopublication/nanopub-java/commit/7f0b6e4767d93e08fab9c19e0b04f82d47bf939a))
* **sem-release:** update Docker build commands and asset label for versioning ([01d16c6](https://github.com/Nanopublication/nanopub-java/commit/01d16c6dc384ffb16bc4d15651cc3c38524b9e34))
