package kr.acda.arccore.snapshot.runtime.serialization

import kr.acda.arccore.snapshot.runtime.model.RuntimeSnapshot
import kr.acda.arccore.snapshot.runtime.exception.SnapshotSerializationException

object NoOpSerializer : RuntimeStateSerializer {
    override val formatName = "noop"
    override fun serialize(snapshot: RuntimeSnapshot): ByteArray = ByteArray(0)
    override fun deserialize(data: ByteArray): RuntimeSnapshot =
        throw SnapshotSerializationException("noop", "NoOpSerializer cannot deserialize")
}
