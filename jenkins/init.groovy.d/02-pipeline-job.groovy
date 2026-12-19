import jenkins.model.Jenkins
import com.cloudbees.hudson.plugins.folder.Folder
import org.jenkinsci.plugins.workflow.job.WorkflowJob
import org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition
import hudson.plugins.git.GitSCM
import hudson.plugins.git.BranchSpec
import hudson.plugins.git.UserRemoteConfig
import jenkins.plugins.git.GitSCMSource
import jenkins.plugins.git.GitBranchSCMHead
import jenkins.scm.api.SCMSource
import org.jenkinsci.plugins.workflow.libs.LibraryConfiguration
import org.jenkinsci.plugins.workflow.libs.SCMSourceRetriever

// Job "tp30-pipeline" pret a l emploi : pointe vers le depot cloneable
// depuis l interieur du conteneur (TP30_REPO_URL injecte par docker-compose).
// Idempotent : la definition est (re)appliquee a chaque demarrage.
//
// Le job est place dans un dossier "tp30" qui expose une "Global Pipeline
// Library" implicite => le Jenkinsfile est considere comme fiable (Trusted)
// et s execute HORS sandbox Groovy. C est le mecanisme prevu pour les
// pipelines d equipe ; sinon les appels docker.build()/inside() sont refusés.
def instance = Jenkins.get()
def repoUrl = System.getenv('TP30_REPO_URL') ?: 'https://github.com/votre-compte/tp30-cicd.git'
def branch = System.getenv('TP30_REPO_BRANCH') ?: 'tp30/lab'
def jobName = 'tp30-pipeline'
def folderName = 'tp30'

def folder = instance.getItem(folderName)
if (!(folder instanceof Folder)) {
    folder = instance.createProject(Folder, folderName)
    folder.description = 'Projet TP 30 - Pipeline CI/CD (Jenkins + GitHub + Docker + ngrok)'
    folder.save()
}

def job = folder.getItem(jobName) as WorkflowJob
if (job == null) {
    job = folder.createProject(WorkflowJob, jobName)
}

def remote = new UserRemoteConfig(repoUrl, null, null, null)
def scm = new GitSCM(
        Collections.singletonList(remote),
        Collections.singletonList(new BranchSpec("*/${branch}")),
        false, Collections.emptyList(), null, null, null)

job.setDefinition(new CpsScmFlowDefinition(scm, 'Jenkinsfile'))
job.save()
println "[init] Job ${folderName}/${jobName} configure vers ${repoUrl} (branche ${branch})"