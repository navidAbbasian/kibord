package com.navidabbasian.kibord.server

import java.sql.Connection
import java.util.UUID
import javax.sql.DataSource

internal fun Connection.readRollout() =
    rows("select feature,percent from feature_rollout") { it.getString(1) to it.getInt(2) }.toMap()

internal fun Map<String,Int>.allows(feature:String, id:UUID):Boolean =
    Math.floorMod(id.hashCode() xor feature.hashCode(),100) < (this[feature] ?: 100)

// Use the production gate and table, but never commit the temporary settings.
// Other connections see the previous values under PostgreSQL MVCC.
internal fun verifyRollout(ds:DataSource):String = ds.connection.use { c ->
    c.autoCommit = false
    val probe = UUID.randomUUID()
    try {
        c.createStatement().use { it.execute("set local lock_timeout = '2s'") }
        val original = c.readRollout()
        val point = c.setSavepoint()
        for (percent in listOf(0,100)) {
            check(c.write("update feature_rollout set percent=? where feature='shop'",percent)==1)
            check(c.readRollout().allows("shop",probe) == (percent==100))
        }
        c.rollback(point)
        check(c.readRollout()==original)
        "off-on-restored"
    } finally {
        c.rollback()
    }
}
