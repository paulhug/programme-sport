package com.programmesport.adaptive

import com.programmesport.InputLimits
import com.programmesport.MapTileResponse
import com.programmesport.map.VectorBasemapSource
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.security.MessageDigest

/** D48: immutable upstream Noto PBF assets. No generated SDF, host authority or network permission. */
internal class BundledMapGlyphs(private val open: (String) -> InputStream) {
    fun read(url: String): MapTileResponse? {
        if (VectorBasemapSource.resource(url)?.kind != VectorBasemapSource.Kind.GLYPH) return null
        // resource() has already required the exact host, encoding, range, and no query/fragment.
        val key = URI(url).rawPath.removePrefix("/fonts/").removeSuffix(".pbf").replace("%20", " ")
        val expected = HASHES[key] ?: return null // Other Unicode blocks retain the existing guarded path.
        val bytes = try { open("map-glyphs/openfreemap-v1/$key.pbf").use { InputLimits.read(it, MAX_BYTES) } }
            catch (failure: IllegalArgumentException) { throw IOException("Glyphes embarqués trop volumineux", failure) }
        val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        if (actual != expected || !MapResourcePayload.cacheable(url, bytes))
            throw IOException("Glyphes embarqués invalides")
        // No HTTP took place; these APK assets do not need an additional disposable SDK disk copy.
        return MapTileResponse(200, bytes, cacheControl = "no-store", downloadedBytes = 0)
    }

    companion object {
        internal const val MAX_BYTES = 192 * 1024
        private val HASHES = mapOf(
            "Noto Sans Bold/0-255" to "f60ce4cb899455c2203bd8293b550394ade53ffce8032bf9cc7f59255e49259c",
            "Noto Sans Bold/11264-11519" to "9a6df0f7419f916337230298c2e46264075060a445205834a7be57e41c81a958",
            "Noto Sans Bold/256-511" to "77c830f114b84a58f8829ca1eac4627a6a688bbce4bdb6a04de00f98fa74bb52",
            "Noto Sans Bold/42752-43007" to "9d542db96c903e12bb9aaf9eb85443f99d2b49f32571d1db1b14a125044ef133",
            "Noto Sans Bold/43776-44031" to "42e65e4362bcfae3609d13e8919960b08fbea104808f6e6522f4c915d767e45c",
            "Noto Sans Bold/512-767" to "c0f1fee1a46851224f1c962c6f3d35bd450122125ed18870f39e82d0b962a545",
            "Noto Sans Bold/768-1023" to "3c7ea7f7b52a97c75bfc123a303badd4fd7c5eaa1bfe66ebaba38cf3fce16ee7",
            "Noto Sans Bold/7680-7935" to "abe63a2773dd655bfbcd400b431add586e3da5e6e4801b74774e4a089a56dc29",
            "Noto Sans Bold/8192-8447" to "f31c3c9dcacbd7f9760462c0af5017d9c9f2a9543ab4938476f7a13ffabf0acf",
            "Noto Sans Bold/8448-8703" to "4ae71fe9df8ddbce5fa437d5d9db6846cdd0fa3dd11d2aff621b62f6a14f4701",
            "Noto Sans Italic/0-255" to "ae9c8894b4d2b6297da76a2e875685046f1f037f1a571ae006160a5540406086",
            "Noto Sans Italic/11264-11519" to "0a114bba4697306fa3f117d3030eba78cf754c24a23dfeda0d3c8f4edae1ff6d",
            "Noto Sans Italic/256-511" to "82be737a8568cc3ef2beaa3f137d8698740ffef1b880076f21c2796c9e0c8c00",
            "Noto Sans Italic/42752-43007" to "8ebc2cffbdcf11e524feee7ed5a6f48e121612b990482e109ee8024a77938cd1",
            "Noto Sans Italic/43776-44031" to "5171d15c4178319041262691b9aec6125ae3ebcfb4c2f11e15ad49e0da72b93d",
            "Noto Sans Italic/512-767" to "a7faf853b1a74e21a91cf895e104fc63b53ae5a0ae7bcf1e552b95d48c664310",
            "Noto Sans Italic/768-1023" to "1d818e823729580b3f6185748b79ae50e73da5eb5bc753e82eb22acca17d817c",
            "Noto Sans Italic/7680-7935" to "200d1c91ac1cf3201331b31bc498588ba0d5ee35e5ec5513d6dd23eaa3a1d5aa",
            "Noto Sans Italic/8192-8447" to "da51f9be11f7bddc1c5ea052c1305eb9440790ad7cb79bf27e57f7a04c952427",
            "Noto Sans Italic/8448-8703" to "e3b294c87693421d1710f4f846d842da6cf042be3e3ec77c20a8b77fc33bc49d",
            "Noto Sans Regular/0-255" to "ef1f38a3f1978591e846e9eaddf8a54f7047f546fc6aaed7872cc53151a5de78",
            "Noto Sans Regular/11264-11519" to "5fef3fa21327b0a38e8f650fd3e6edd26aa7e11ac32a39915da7115e9d9366b2",
            "Noto Sans Regular/256-511" to "992557f9e2574cfb9a75e16c7b52832578849772b7c9a6e480d6213fb008fe5d",
            "Noto Sans Regular/42752-43007" to "79a223006f9c012f93f89f6785b0fa8b48c3a27e19cd67c181f3f0973afd2367",
            "Noto Sans Regular/43776-44031" to "85619b8d3bb18a437720f6f28b1981c9763317bc77be339cac993a8751edb045",
            "Noto Sans Regular/512-767" to "a4c5cdf9623cb0bf7e9c6b0e8be4bf38b524bc29819dd2276c8ca63d5e43dd21",
            "Noto Sans Regular/768-1023" to "6e27cdd6edce5b11c469a24b333ecefc0d4b082491b71d6924ce0be6eeba71c3",
            "Noto Sans Regular/7680-7935" to "21672116227dc22128cb43a58ae19d4bc5ebb5d7d321600317d2df828dced514",
            "Noto Sans Regular/8192-8447" to "f061e5b4e42e5925228534d8822b423a029569263db09f5ce44573600d45295f",
            "Noto Sans Regular/8448-8703" to "9e333bdeee3c44c429fb7f6911b3c1602a69402d541908832282d5eb3a467003",
        )
    }
}
