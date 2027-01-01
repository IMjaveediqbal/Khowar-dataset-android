package com.example.account
import kotlinx.coroutines.CancellationException
interface ManagedPasswordGateway{fun currentEmail():String?;suspend fun updatePassword(newPassword:String);suspend fun signInAgain(email:String,password:String);suspend fun completeChange();suspend fun refreshToken()}
class PasswordSetupIncompleteException(cause:Throwable):Exception(cause)
/** Replaces a managed temporary password and completes the server-side transition. */
class ManagedPasswordFlow(private val gateway:ManagedPasswordGateway){
 suspend fun change(newPassword:String){
  val email=requireNotNull(gateway.currentEmail()){"Sign in first."}
  gateway.updatePassword(newPassword)
  try{gateway.signInAgain(email,newPassword);gateway.completeChange()}catch(e:CancellationException){throw e}catch(e:Exception){throw PasswordSetupIncompleteException(e)}
  try{gateway.refreshToken()}catch(e:CancellationException){throw e}catch(_:Exception){/* Server completion succeeded; next token refresh picks up the claim. */}
 }
}
