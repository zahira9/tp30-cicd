import jenkins.model.Jenkins
import org.jenkinsci.plugins.workflow.job.WorkflowJob
import org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition
import hudson.plugins.git.GitSCM
import hudson.plugins.git.BranchSpec
import hudson.plugins.git.UserRemoteConfig

// Job "tp30-pipeline" pret a l emploi : pointe vers le depot cloneable
// depuis l interieur du conteneur (TP30_REPO_URL injecte par docker-compose).
// Idempotent : la definition est (re)appliquee a chaque demarrage.
def instance = Jenkins.get()
def repoUrl = System.getenv('TP30_REPO_URL') ?: 'https://github.com/votre-compte/tp30-cicd.git'
def branch = System.getenv('TP30_REPO_BRANCH') ?: 'tp30/lab'
def jobName = 'tp30-pipeline'

def job = instance.getItem(jobName) as WorkflowJob
if (job == null) {
    job = instance.createProject(WorkflowJob, jobName)
}

def remote = new UserRemoteConfig(repoUrl, null, null, null)
def scm = new GitSCM(
        Collections.singletonList(remote),
        Collections.singletonList(new BranchSpec("*/${branch}")),
        false, Collections.emptyList(), null, null, null)

job.setDefinition(new CpsScmFlowDefinition(scm, 'Jenkinsfile'))
job.save()
println "[init] Job ${jobName} configure vers ${repoUrl} (branche ${branch})"