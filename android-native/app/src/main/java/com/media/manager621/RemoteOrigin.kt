package com.media.manager621
import java.net.URI

internal fun sameOrigin(base: URI, href:String):URI {
    val next=base.resolve(href)
    require(base.scheme=="https" && next.scheme==base.scheme && base.host!=null &&
        base.host.equals(next.host,true) && base.port==next.port && next.userInfo==null &&
        base.userInfo==null && next.fragment==null) { "Only the configured HTTPS server is allowed" }
    return next
}
