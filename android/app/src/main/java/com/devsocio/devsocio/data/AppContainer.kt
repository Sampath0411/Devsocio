package com.devsocio.devsocio.data

import android.content.Context
import com.devsocio.devsocio.core.LocalPrefs
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import okhttp3.OkHttpClient

/** Application-level dependency container (manual DI - no Hilt). */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    init {
        if (FirebaseApp.getApps(appContext).isEmpty()) FirebaseApp.initializeApp(appContext)
    }

    val prefs: LocalPrefs = LocalPrefs(appContext)
    val auth: FirebaseAuth = FirebaseAuth.getInstance()
    val db: FirebaseFirestore = FirebaseFirestore.getInstance()
    val httpClient: OkHttpClient = HttpApi.defaultClient()
    val httpApi: HttpApi = HttpApi(httpClient, auth)

    val creditsApi: CreditsApi = CreditsApi(httpApi)
    val socialApi: SocialApi = SocialApi(httpApi)
    val adminApi: AdminApi = AdminApi(httpApi)
    val aiClient: AiClient = AiClient(httpApi)
    val uploadClient: UploadClient = UploadClient(httpClient)
    val linkPreviewClient: LinkPreviewClient = LinkPreviewClient(httpClient)
    val githubClient: GithubClient = GithubClient(httpClient)

    val authRepository: AuthRepository = AuthRepository(appContext, auth, db)
    val userRepository: UserRepository = UserRepository(db, socialApi, adminApi)
    val postRepository: PostRepository = PostRepository(db, socialApi)
    val socialRepository: SocialRepository = SocialRepository(db, auth, creditsApi)
    val messageRepository: MessageRepository = MessageRepository(db, socialRepository, creditsApi)
    val agentClient: AgentClient = AgentClient(httpApi, socialRepository, userRepository, postRepository)
}
