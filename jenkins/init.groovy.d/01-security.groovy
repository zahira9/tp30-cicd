import jenkins.model.Jenkins
import hudson.security.FullControlOnceLoggedInAuthorizationStrategy
import hudson.security.HudsonPrivateSecurityRealm

def instance = Jenkins.get()

if (!instance.isUseSecurity()) {
    def realm = new HudsonPrivateSecurityRealm(false)
    realm.createAccount('admin', 'admin')
    instance.setSecurityRealm(realm)

    def strategy = new FullControlOnceLoggedInAuthorizationStrategy()
    strategy.setAllowAnonymousRead(false)
    instance.setAuthorizationStrategy(strategy)

    instance.save()
    println '[init] Securite configuree : admin/admin'
}
