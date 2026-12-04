
package com.eagle.familycall.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

object IncomingCallRepository {

    private val database = FirebaseDatabase.getInstance().reference

    private fun currentUid(): String =
        FirebaseAuth.getInstance().currentUser?.uid
            ?: throw Exception("Please sign in first")

    fun listen(
        onIncomingCall: (CallModel) -> Unit,
        onError: (String) -> Unit
    ): ChildEventListener {

        val uid = currentUid()
        val inbox = database.child("incomingCalls").child(uid)

        val listener = object : ChildEventListener {

            override fun onChildAdded(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) {
                val callId = snapshot.key ?: return

                database.child("calls")
                    .child(callId)
                    .addListenerForSingleValueEvent(
                        object : ValueEventListener {

                            override fun onDataChange(
                                callSnapshot: DataSnapshot
                            ) {
                                val call = callSnapshot
                                    .getValue(CallModel::class.java)

                                if (
                                    call != null &&
                                    call.calleeId == uid &&
                                    call.status == "ringing"
                                ) {
                                    onIncomingCall(call)
                                } else {
                                    inbox.child(callId).removeValue()
                                }
                            }

                            override fun onCancelled(
                                error: DatabaseError
                            ) {
                                onError(error.message)
                            }
                        }
                    )
            }

            override fun onChildChanged(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) = Unit

            override fun onChildRemoved(
                snapshot: DataSnapshot
            ) = Unit

            override fun onChildMoved(
                snapshot: DataSnapshot,
                previousChildName: String?
            ) = Unit

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }

        inbox.addChildEventListener(listener)
        return listener
    }

    fun stopListening(listener: ChildEventListener) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return

        database.child("incomingCalls")
            .child(uid)
            .removeEventListener(listener)
    }
}
