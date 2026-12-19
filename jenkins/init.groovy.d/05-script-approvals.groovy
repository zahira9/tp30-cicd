import jenkins.model.Jenkins
import org.jenkinsci.plugins.scriptsecurity.scripts.ScriptApproval

// Le pipeline (declaratif, sandbox) appelle l'API docker-workflow. Jenkins
// enregistre ces appels sous la forme "GroovyObject invokeMethod ..." : il faut
// approuver exactement cette forme (sinon le build echoue en RejectedAccess).
// En production : approbation manuelle, ou Jenkinsfile dans un dossier
// "Trusted" pour supprimer totalement le sandbox.
def signatures = [
    'method groovy.lang.GroovyObject invokeMethod java.lang.String java.lang.Object (org.jenkinsci.plugins.docker.workflow.Docker$Image build java.lang.String)',
    'method groovy.lang.GroovyObject invokeMethod java.lang.String java.lang.Object (org.jenkinsci.plugins.docker.workflow.Docker image java.lang.String)',
    'method groovy.lang.GroovyObject invokeMethod java.lang.String java.lang.Object (org.jenkinsci.plugins.docker.workflow.Docker$Image inside java.lang.String groovy.lang.Closure)',
    'method groovy.lang.GroovyObject invokeMethod java.lang.String java.lang.Object (org.jenkinsci.plugins.docker.workflow.Docker$Image withRun groovy.lang.Closure)',
    'method org.jenkinsci.plugins.docker.workflow.Docker image java.lang.String',
    'method org.jenkinsci.plugins.docker.workflow.Docker$Image build java.lang.String',
    'method org.jenkinsci.plugins.docker.workflow.Docker$Image inside java.lang.String groovy.lang.Closure',
]

def approval = ScriptApproval.get()
int added = 0
signatures.each { sig ->
    if (!approval.getApprovedSignatures().contains(sig)) {
        approval.approveSignature(sig)
        added++
    }
}
approval.save()
println "[init] Script approval : ${added} signature(s) approuvee(s)"
