package com.securevault.app.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.securevault.app.model.VaultedApp
import com.securevault.app.utils.VaultRepository

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VaultRepository(application)
    private val _apps = MutableLiveData<List<VaultedApp>>(emptyList())
    val apps: LiveData<List<VaultedApp>> = _apps

    init { refresh() }

    fun refresh() { _apps.postValue(repository.getAll()) }

    fun delete(id: String) {
        repository.delete(id)
        refresh()
    }
}
