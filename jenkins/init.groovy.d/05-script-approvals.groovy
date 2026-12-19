import jenkins.model.Jenkins
import org.jenkinsci.plugins.scriptsecurity.scripts.ScriptApproval

// La sandbox Groovy de Jenkins rejette les appels docker-workflow
// (docker.build(), docker.image().inside()...). Jenkins enregistre ces appels
// sous la signature *generique* "GroovyObject invokeMethod" : c'est cet
// enregistrement qu'il faut approuver (la forme detaillee avec "$" n'est pas
// valide par le whitelist statique de script-security).
// En contexte de TP, le pipeline est de confiance : approbation automatique.
def signatures = [
    'method groovy.lang.GroovyObject invokeMethod java.lang.String java.lang.Object',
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
