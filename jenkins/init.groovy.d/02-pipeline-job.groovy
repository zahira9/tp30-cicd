import jenkins.model.Jenkins
import org.jenkinsci.plugins.workflow.job.WorkflowJob
import org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition
import hudson.plugins.git.GitSCM
import hudson.plugins.git.BranchSpec
import hudson.plugins.git.UserRemoteConfig

// Job "tp30-pipeline" pret a l'emploi : il pointe vers le depot cloneable
// depuis l'interieur du conteneur (TP30_REPO_URL injecte par docker-compose).
def instance = Jenkins.get()
def repoUrl = System.getenv('TP30_REPO_URL') ?: 'https://github.com/votre-compte/tp30-cicd.git'
def branch = System.getenv('TP30_REPO_BRANCH') ?: 'tp30/lab'
def jobName = 'tp30-pipeline'

if (instance.getItem(jobName) == null) {
    def job = instance.createProject(WorkflowJob, jobName)

    def scm = new GitSCM([new UserRemoteConfig(repoUrl, null, null, null)])
    scm.branches = [new BranchSpec("*/${branch}")]

    job.setDefinition(new CpsScmFlowDefinition(scm, 'Jenkinsfile'))
    job.save()
    println "[init] Job ${jobName} cree vers ${repoUrl} (branche ${branch})"
}