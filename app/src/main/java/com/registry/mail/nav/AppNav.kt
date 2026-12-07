package com.registry.mail.nav

import androidx.compose.runtime.staticCompositionLocalOf
import com.registry.mail.data.Repository

object R {
    const val DASH = "dashboard"
    const val ADD = "add?personId={personId}"
    const val EDIT = "edit/{id}"
    const val PERSONNEL = "personnel"
    const val PERSON_NEW = "person_new"
    const val PERSON_EDIT = "person_edit/{id}"
    const val PERSON = "person/{id}"
    const val REGISTRY = "registry"
    const val NOTIF = "notif/{id}"
    const val GALLERY = "gallery/{id}?index={index}"
    const val SEARCH = "search"
    const val REPORTS = "reports"
    const val EXPORT = "export"
    const val BACKUP = "backup"
    const val SETTINGS = "settings"
    const val LISTS = "lists"

    fun add(personId: Long? = null) = "add?personId=${personId ?: -1L}"
    fun edit(id: Long) = "edit/$id"
    fun notif(id: Long) = "notif/$id"
    fun person(id: Long) = "person/$id"
    fun personEdit(id: Long) = "person_edit/$id"
    fun gallery(id: Long, index: Int) = "gallery/$id?index=$index"
}

val LocalRepo = staticCompositionLocalOf<Repository> { error("Repository not provided") }
