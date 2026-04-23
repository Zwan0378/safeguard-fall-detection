package com.groupnine.safeguard.data

open class User(
    val name: String,
    var status: Status = Status.OFFLINE,
    var battery: Int = 100
)

class ActiveUser(
    name: String,
    val seniors: MutableList<User> = mutableListOf(),
    val carers: MutableList<User> = mutableListOf()
) : User(name, Status.ACTIVE) {
    fun addSenior(user: User) {
        this.seniors.add(user);
    }

    fun addCarer(user: User) {
        this.carers.add(user);
    }

    fun isSenior(): Boolean {
        return this.carers.isNotEmpty()
    }

    fun isCarer(): Boolean {
        return this.seniors.isNotEmpty()
    }
}