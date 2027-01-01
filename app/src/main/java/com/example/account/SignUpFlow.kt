package com.example.account
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AccountSnapshot(val uid: String, val email: String?, val isAnonymous: Boolean)
data class PendingSignUp(val email: String, val displayName: String)
interface PendingSignUpStore { fun load(): PendingSignUp?; fun save(pending: PendingSignUp); fun clear() }
interface SignUpGateway {
 fun currentAccount(): AccountSnapshot?
 suspend fun createAccount(email: String, password: String)
 suspend fun linkAnonymousAccount(email: String, password: String)
 suspend fun reauthenticate(email: String, password: String)
 suspend fun profileExists(uid: String): Boolean
 suspend fun saveProfile(uid: String, displayName: String)
 suspend fun sendVerificationEmail(uid: String)
}
class ProfileSetupException(cause: Throwable) : Exception(cause)

/** Resumable account/profile setup. Passwords are never persisted. */
class SignUpFlow(private val gateway: SignUpGateway, private val store: PendingSignUpStore) {
 private val profileLock = Mutex()
 suspend fun signUp(email: String, password: String, displayName: String) {
  val address=email.trim(); require(address.isNotEmpty()) { "Email is required." }
  val account=gateway.currentAccount()
  val pending=PendingSignUp(address, usableName(displayName) ?: DEFAULT_NAME)
  store.save(pending)
  val resuming=account!=null && !account.isAnonymous && sameEmail(account.email,address) && sameEmail(store.load()?.email,address)
  when { resuming -> gateway.reauthenticate(address,password); account?.isAnonymous==true -> gateway.linkAnonymousAccount(address,password); else -> gateway.createAccount(address,password) }
  try { finishProfile(address,null) } catch(e:CancellationException){throw e} catch(e:Exception){throw ProfileSetupException(e)}
 }
 suspend fun finishProfile(email:String,fallbackName:String?):Boolean=profileLock.withLock {
  val address=email.trim(); val account=gateway.currentAccount()
  if(account==null || account.isAnonymous || !sameEmail(account.email,address)) return@withLock false
  val uid=account.uid
  val stored=store.load()
  var pending=stored?.takeIf{sameEmail(it.email,address)}
  val exists=gateway.profileExists(uid)
  require(gateway.currentAccount()?.uid==uid){"Account changed; sign in again."}
  if(!exists){
   val name=pending?.displayName ?: usableName(fallbackName) ?: DEFAULT_NAME
   if(pending==null && stored==null){pending=PendingSignUp(address,name);store.save(pending)}
   require(gateway.currentAccount()?.uid==uid){"Account changed; sign in again."}
   gateway.saveProfile(uid,name)
  }
  // If a different account has pending recovery, do not overwrite or clear its data.
  if(pending!=null){
   require(gateway.currentAccount()?.uid==uid){"Account changed; sign in again."}
   gateway.sendVerificationEmail(uid)
   store.clear()
  } else if(!exists && stored!=null) {
   // Complete verification for this account while preserving the other account's pending state.
   gateway.sendVerificationEmail(uid)
  }
  !exists
 }
 private fun usableName(name:String?)=name?.trim()?.takeIf{it.length in 2..100}
 private fun sameEmail(a:String?,b:String?)=a!=null&&b!=null&&a.trim().equals(b.trim(),ignoreCase=true)
 private companion object{const val DEFAULT_NAME="Contributor"}
}
