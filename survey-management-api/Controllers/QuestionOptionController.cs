using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SurveyAPI.Data;
using SurveyAPI.DTOs;
using SurveyAPI.Models;

namespace SurveyAPI.Controllers
{
    [ApiController]
    [Route("api/[controller]")]
    public class QuestionOptionController : ControllerBase
    {
        private readonly AppDbContext _context;

        public QuestionOptionController(AppDbContext context)
        {
            _context = context;
        }

        [HttpPost]
        public async Task<IActionResult> Create([FromBody] QuestionOptionCreateDto dto)
        {
            var questionExists = await _context.Questions.AnyAsync(q => q.Id == dto.QuestionId);
            if (!questionExists)
            {
                return BadRequest(new { message = "Question does not exist." });
            }

            var option = new QuestionOption
            {
                QuestionId = dto.QuestionId,
                OptionText = dto.OptionText
            };

            _context.QuestionOptions.Add(option);
            await _context.SaveChangesAsync();

            return Ok(option);
        }

        [HttpGet("question/{questionId}")]
        public async Task<IActionResult> GetByQuestion(int questionId)
        {
            var options = await _context.QuestionOptions
                .Where(o => o.QuestionId == questionId)
                .ToListAsync();

            return Ok(options);
        }

        [HttpPut("{id}")]
        public async Task<IActionResult> Update(int id, [FromBody] QuestionOptionUpdateDto dto)
        {
            var option = await _context.QuestionOptions.FindAsync(id);
            if (option == null)
            {
                return NotFound(new { message = "Option not found." });
            }

            option.OptionText = dto.OptionText;
            await _context.SaveChangesAsync();

            return Ok(option);
        }

        [HttpDelete("{id}")]
        public async Task<IActionResult> Delete(int id)
        {
            var option = await _context.QuestionOptions.FindAsync(id);
            if (option == null)
            {
                return NotFound(new { message = "Option not found." });
            }

            _context.QuestionOptions.Remove(option);
            await _context.SaveChangesAsync();

            return Ok(new { message = "Option deleted successfully." });
        }
    }
}