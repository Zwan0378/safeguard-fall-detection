package com.groupnine.safeguard.data

open class User(
    val uid: String,
    val name: String,
    val status: Status = Status.SAFE
)

class ActiveUser(
    uid: String,
    name: String,
    val seniors: MutableList<User> = mutableListOf(),
    val carers: MutableList<User> = mutableListOf()
) : User(uid, name) {
    fun addSenior(user: User) {
        this.seniors.add(user)
    }

    fun addCarer(user: User) {
        this.carers.add(user)
    }

    fun isSenior(): Boolean {
        return this.carers.isNotEmpty()
    }

    fun isCarer(): Boolean {
        return this.seniors.isNotEmpty()
    }
}