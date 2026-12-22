if (providers.gradleProperty("localTemplateModels").map(String::toBooleanStrict).getOrElse(false)) {
    allprojects {
        configurations.configureEach {
            resolutionStrategy.dependencySubstitution {
                substitute(module("no.nav.pensjon.brev:pensjon-api-model"))
                    .using(project(":pensjon:pensjon-api-model"))
                substitute(module("no.nav.pensjon.alder.brev:alder-api-model"))
                    .using(project(":alder:alder-api-model"))
                substitute(module("no.nav.pensjon.ufoere.brev:ufoere-api-model"))
                    .using(project(":ufoere:ufoere-api-model"))
            }
        }
    }
}
