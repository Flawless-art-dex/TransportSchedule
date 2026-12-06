package com.example.transportschedule.data.repo

import com.example.transportschedule.data.local.UserDao
import com.example.transportschedule.data.local.UserEntity
import com.example.transportschedule.domain.PasswordHasher
import com.example.transportschedule.domain.Validators

sealed class AuthResult {
    data class Success(val userId: Long, val name: String) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

class AuthRepository(private val userDao: UserDao) {

    suspend fun register(name: String, email: String, password: String): AuthResult {
        if (!Validators.isValidName(name)) return AuthResult.Error("Введите имя (не менее 2 символов)")
        if (!Validators.isValidEmail(email)) return AuthResult.Error("Некорректный адрес электронной почты")
        Validators.passwordError(password)?.let { return AuthResult.Error(it) }

        val normalized = email.trim().lowercase()
        if (userDao.findByEmail(normalized) != null) {
            return AuthResult.Error("Пользователь с таким email уже существует")
        }
        val salt = PasswordHasher.newSalt()
        val id = userDao.insert(
            UserEntity(
                email = normalized,
                name = name.trim(),
                salt = salt,
                passwordHash = PasswordHasher.hash(salt, password)
            )
        )
        return AuthResult.Success(id, name.trim())
    }

    suspend fun login(email: String, password: String): AuthResult {
        val user = userDao.findByEmail(email.trim().lowercase())
            ?: return AuthResult.Error("Неверный email или пароль")
        return if (PasswordHasher.hash(user.salt, password) == user.passwordHash) {
            AuthResult.Success(user.id, user.name)
        } else {
            AuthResult.Error("Неверный email или пароль")
        }
    }
}
