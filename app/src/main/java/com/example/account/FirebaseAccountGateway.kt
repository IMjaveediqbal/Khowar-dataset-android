package com.example.account
import android.content.Context
import com.example.data.repository.KhowarRepository
import com.example.data.repository.RbacRemoteService
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

class FirebaseAccountGateway(private val auth:FirebaseAuth,private val repository:KhowarRepository,private val rbac:RbacRemoteService):SignUpGateway,ManagedPasswordGateway{
 private fun user():FirebaseUser=auth.currentUser?:error("Sign in first.")
 override fun currentAccount()=auth.currentUser?.let{AccountSnapshot(it.uid,it.email,it.isAnonymous)}
 override fun currentEmail()=auth.currentUser?.email
 override suspend fun createAccount(email:String,password:String){auth.createUserWithEmailAndPassword(email,password).await()}
 override suspend fun linkAnonymousAccount(email:String,password:String){user().linkWithCredential(EmailAuthProvider.getCredential(email,password)).await()}
 override suspend fun reauthenticate(email:String,password:String){user().reauthenticate(EmailAuthProvider.getCredential(email,password)).await()}
 override suspend fun profileExists(uid:String):Boolean{check(user().uid==uid){"Account changed; sign in again."};return FirebaseFirestore.getInstance().collection("users").document(uid).get(Source.SERVER).await().exists()}
 override suspend fun saveProfile(uid:String,displayName:String){check(user().uid==uid){"Account changed; sign in again."};repository.registerOrLoginUser(displayName,"","Chitral");check(user().uid==uid){"Account changed; sign in again."}}
 override suspend fun sendVerificationEmail(uid:String){check(user().uid==uid){"Account changed; sign in again."};user().sendEmailVerification().await()}
 override suspend fun updatePassword(newPassword:String){user().updatePassword(newPassword).await()}
 // Backend compares passwordUpdatedAt with auth_time, which requires a fresh sign-in.
 override suspend fun signInAgain(email:String,password:String){val result=auth.signInWithEmailAndPassword(email,password).await();check(result.user?.email.equals(email,ignoreCase=true)){"Signed-in account does not match."}}
 override suspend fun completeChange(){rbac.completeManagedPasswordChange(auth.app.options.apiKey).getOrThrow()}
 override suspend fun refreshToken(){user().getIdToken(true).await()}
}
class PreferencesPendingSignUpStore(context:Context):PendingSignUpStore{
 private val preferences=context.getSharedPreferences("pending_sign_up",Context.MODE_PRIVATE)
 override fun load():PendingSignUp?{val email=preferences.getString("email",null)?:return null;val name=preferences.getString("name",null)?:return null;return PendingSignUp(email,name)}
 override fun save(pending:PendingSignUp){check(preferences.edit().putString("email",pending.email).putString("name",pending.displayName).commit()){"Could not save sign-up recovery information. Please try again."}}
 override fun clear(){check(preferences.edit().clear().commit()){"Could not clear completed sign-up recovery information."}}
}
