import jenkins.model.Jenkins
import hudson.security.csrf.DefaultCrumbIssuer

// Un TP entierement local n'a pas besoin de protection CSRF ; la desactiver
// permet de declencher un build simplement ou par un webhook ngrok/GitHub.
// (En production : conserver CSRF et utiliser un token d'API.)
def instance = Jenkins.get()
try {
    instance.setCrumbIssuer(null)
    instance.save()
    println '[init] CSRF desactive (context pedagogique uniquement)'
} catch (e) {
    println "[init] CSRF non modifie : ${e.message}"
}