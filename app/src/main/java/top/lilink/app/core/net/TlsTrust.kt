package top.lilink.app.core.net

import android.content.Context
import okhttp3.OkHttpClient
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import top.lilink.app.R

/**
 * Builds the single OkHttp client the app talks to the LiLink API with.
 *
 * api.lilink.top serves a Let's Encrypt chain of the 2025 generation:
 * `api.lilink.top` <- `YE2` <- `Root YE` <- `ISRG Root X2` (cross-signed by `ISRG Root X1`).
 * Android 7.x system trust stores only know `ISRG Root X1`, so the handshake fails with
 * `SSLHandshakeException: Unacceptable certificate: CN=YE2` even though the chain is valid.
 *
 * We therefore keep the platform trust store as-is and add one extra anchor: a bundled copy
 * of ISRG Root X2 in `res/raw`. Nothing is weakened — no hostname verifier is replaced and
 * no CA is trusted beyond that single public root.
 */
internal object TlsTrust {

    private fun buildClient(context: Context): OkHttpClient {
        val system = trustManagerOf(null)
        val extra = trustManagerOf(keystoreWithBundledRoot(context))
        val composite = CompositeTrustManager(listOf(system, extra))
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<X509TrustManager>(composite), null)
        }
        return OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .sslSocketFactory(sslContext.socketFactory, composite)
            .build()
    }

    @Volatile
    private var cached: OkHttpClient? = null

    fun client(context: Context): OkHttpClient =
        cached ?: synchronized(this) {
            cached ?: buildClient(context.applicationContext).also { cached = it }
        }

    private fun keystoreWithBundledRoot(context: Context): KeyStore {
        val certificate = context.resources.openRawResource(R.raw.isrg_root_x2).use { stream ->
            CertificateFactory.getInstance("X.509").generateCertificate(stream) as X509Certificate
        }
        return KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setCertificateEntry("isrg-root-x2", certificate)
        }
    }

    private fun trustManagerOf(keyStore: KeyStore?): X509TrustManager {
        val factory = TrustManagerFactory
            .getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(keyStore) }
        return factory.trustManagers.filterIsInstance<X509TrustManager>().first()
    }

    /**
     * Accepts a chain when *any* delegate accepts it, so the platform store keeps working on
     * new devices and the bundled root covers devices that predate the CA.
     */
    private class CompositeTrustManager(
        private val delegates: List<X509TrustManager>,
    ) : X509TrustManager {

        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            delegates.first().checkClientTrusted(chain, authType)
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            var rejection: CertificateException? = null
            for (delegate in delegates) {
                try {
                    delegate.checkServerTrusted(chain, authType)
                    return
                } catch (error: CertificateException) {
                    rejection = error
                }
            }
            throw rejection ?: CertificateException("no trust manager accepted the server chain")
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> =
            delegates.flatMap { it.acceptedIssuers.asList() }.toTypedArray()
    }
}
