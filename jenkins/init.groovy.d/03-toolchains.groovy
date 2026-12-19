import jenkins.model.Jenkins
import hudson.model.JDK
import hudson.tools.InstallSourceProperty
import hudson.tasks.Maven.MavenInstallation

// Declare les "tools" utilises par le bloc `tools {}` du Jenkinsfile :
//   jdk 'jdk17'  -> JDK fourni par l'image (jenkins/jenkins:lts-jdk17)
//   maven 'Maven' -> Maven installe dans /opt/maven (voir Dockerfile)
def instance = Jenkins.get()

if (instance.getJDK('jdk17') == null) {
    def installers = [new InstallSourceProperty([])]
    instance.getJDKs().add(new JDK('jdk17', System.getenv('JAVA_HOME'), installers))
}

def mavenDesc = instance.getDescriptorByType(MavenInstallation.DescriptorImpl)
if (!mavenDesc.getInstallations().any { it.name == 'Maven' }) {
    mavenDesc.setInstallations(new MavenInstallation('Maven', '/opt/maven', null))
}

instance.save()
println '[init] Toolchains declarés : jdk17 + Maven (/opt/maven)'
