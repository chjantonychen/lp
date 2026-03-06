package com.location.control

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.location.control.util.PreferencesManager
import com.location.control.util.LogManager

class LoginActivity : AppCompatActivity() {

    private val TAG = "LoginActivity"

    private lateinit var etUsername: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var etConfirmPassword: TextInputEditText
    private lateinit var tilConfirmPassword: TextInputLayout
    private lateinit var btnLogin: Button
    private lateinit var btnRegister: Button
    private lateinit var tvError: TextView

    private lateinit var prefsManager: PreferencesManager

    private var isRegisterMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        LogManager.d(TAG, "LoginActivity onCreate started")
        prefsManager = PreferencesManager.getInstance(this)

        // 检查是否已登录
        if (prefsManager.isLoggedIn) {
            LogManager.i(TAG, "User already logged in, going to MainActivity")
            goToMain()
            return
        }

        setContentView(R.layout.activity_login)

        initViews()
        setupListeners()
        LogManager.i(TAG, "LoginActivity onCreate completed")
    }

    private fun initViews() {
        try {
            etUsername = findViewById(R.id.etUsername)
            etPassword = findViewById(R.id.etPassword)
            etConfirmPassword = findViewById(R.id.etConfirmPassword)
            tilConfirmPassword = findViewById(R.id.tilConfirmPassword)
            btnLogin = findViewById(R.id.btnLogin)
            btnRegister = findViewById(R.id.btnRegister)
            tvError = findViewById(R.id.tvError)

            // 恢复保存的用户名
            etUsername.setText(prefsManager.savedUsername)
            LogManager.d(TAG, "Views initialized")
        } catch (e: Exception) {
            LogManager.e(TAG, "Error initializing views", e)
        }
    }

    private fun setupListeners() {
        btnLogin.setOnClickListener {
            if (isRegisterMode) {
                switchToLoginMode()
            } else {
                login()
            }
        }

        btnRegister.setOnClickListener {
            if (isRegisterMode) {
                register()
            } else {
                switchToRegisterMode()
            }
        }
    }

    private fun switchToRegisterMode() {
        isRegisterMode = true
        tilConfirmPassword.visibility = android.view.View.VISIBLE
        btnLogin.text = getString(R.string.login)
        btnRegister.text = getString(R.string.register)
        tvError.visibility = android.view.View.GONE
        LogManager.d(TAG, "Switched to register mode")
    }

    private fun switchToLoginMode() {
        isRegisterMode = false
        tilConfirmPassword.visibility = android.view.View.GONE
        btnLogin.text = getString(R.string.login)
        btnRegister.text = getString(R.string.register)
        tvError.visibility = android.view.View.GONE
        LogManager.d(TAG, "Switched to login mode")
    }

    private fun login() {
        val username = etUsername.text.toString().trim()
        val password = etPassword.text.toString()

        if (username.isEmpty()) {
            showLoginError(getString(R.string.error_username_required))
            return
        }

        if (password.isEmpty()) {
            showLoginError(getString(R.string.error_password_required))
            return
        }

        LogManager.d(TAG, "Attempting login: $username")

        if (prefsManager.validateUser(username, password)) {
            prefsManager.saveLogin(username, password)
            Log.i(TAG, "Login successful: $username")
            LogManager.i(TAG, "Login successful: $username")
            goToMain()
        } else {
            LogManager.w(TAG, "Login failed: invalid credentials for $username")
            showLoginError(getString(R.string.error_invalid_credentials))
        }
    }

    private fun register() {
        val username = etUsername.text.toString().trim()
        val password = etPassword.text.toString()
        val confirmPassword = etConfirmPassword.text.toString()

        if (username.isEmpty()) {
            showLoginError(getString(R.string.error_username_required))
            return
        }

        if (password.isEmpty()) {
            showLoginError(getString(R.string.error_password_required))
            return
        }

        if (password.length < 6) {
            showLoginError(getString(R.string.error_password_too_short))
            return
        }

        if (password != confirmPassword) {
            showLoginError(getString(R.string.error_password_mismatch))
            return
        }

        LogManager.d(TAG, "Registering user: $username")

        if (prefsManager.registerUser(username, password)) {
            Toast.makeText(this, R.string.register_success, Toast.LENGTH_SHORT).show()
            prefsManager.saveLogin(username, password)
            LogManager.i(TAG, "Registration successful: $username")
            goToMain()
        } else {
            LogManager.w(TAG, "Registration failed: user already exists: $username")
            showLoginError(getString(R.string.error_user_exists))
        }
    }

    private fun showLoginError(message: String) {
        tvError.text = message
        tvError.visibility = android.view.View.VISIBLE
        LogManager.w(TAG, "Login error: $message")
    }

    private fun goToMain() {
        LogManager.i(TAG, "Login successful, navigating to MainActivity")
        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)
        finish()
    }
}
