package com.media.manager621
internal fun imageSample(width: Int, height: Int, target: Int): Int {
    require(target > 0)
    var sample = 1
    while (maxOf(width,height).toLong() > target.toLong()*sample && sample < (1 shl 30)) sample *= 2
    return sample
}
