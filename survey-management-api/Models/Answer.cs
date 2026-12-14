namespace SurveyAPI.Models
{
    public class Answer
    {
        public int Id { get; set; }
        public int ResponseId { get; set; }
        public int QuestionId { get; set; }
        public string? AnswerText { get; set; }
        public int? SelectedOptionId { get; set; }

        public Response? Response { get; set; }
        public Question? Question { get; set; }
        public QuestionOption? SelectedOption { get; set; }
    }
}